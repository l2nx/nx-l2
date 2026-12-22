/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.managers.games;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.DerbyTrackZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.DeleteObject;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MonRaceInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.minigame.MonsterRaceBetRepository;
import app.l2nx.highfive.repository.minigame.MonsterRaceRepository;
import app.l2nx.highfive.repository.minigame.model.MonsterRaceBet;
import app.l2nx.highfive.repository.minigame.model.MonsterRaceResult;
import it.unimi.dsi.fastutil.ints.Int2LongAVLTreeMap;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class MonsterRaceManager {
    private static final int LANES = 8;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static MonsterRaceManager instance;

    private static final UUID AGGREGATE_ID = AggregateIds.named(MonsterRaceAggregate.TYPE);

    private final MonsterRaceRepository monsterRaceRepository;
    private final MonsterRaceBetRepository betRepository;
    private final BackgroundQueries queries;
    private final JdbcAggregateOperations template;

    public enum RaceState {
        ACCEPTING_BETS,
        WAITING,
        STARTING_RACE,
        RACE_END
    }

    private static final MusicPlayed SOUND_1 = new MusicPlayed("S_Race");
    private static final SoundPlayed SOUND_2 = new SoundPlayed("ItemSound2.race_start");

    protected static final int[][] CODES = {
        {-1, 0},
        {0, 15322},
        {13765, -1}
    };

    protected final List<Integer> npcTemplates = new ArrayList<>();

    protected final List<HistoryInfo> history = new ArrayList<>();

    protected final Int2LongMap betsPerLane = new Int2LongLinkedOpenHashMap(); // Reset to 0 after every race.

    protected final List<Double> odds = new ArrayList<>();

    protected int raceNumber = 1;

    protected int finalCountdown = 0;

    protected RaceState currentRaceState = RaceState.RACE_END;

    protected MonRaceInfo racePacket;

    private final Npc[] monsters = new Npc[8];

    private int[][] speeds = new int[8][20];

    private int firstPlace;

    private int secondPlace;

    public MonsterRaceManager(
            MonsterRaceRepository monsterRaceRepository,
            MonsterRaceBetRepository betRepository,
            BackgroundQueries queries,
            JdbcAggregateOperations template) {
        this.monsterRaceRepository = monsterRaceRepository;
        this.betRepository = betRepository;
        this.queries = queries;
        this.template = template;
        instance = this;
    }

    /** Null when no race of that id was run. */
    public HistoryInfo getHistoryInfo(int raceId) {
        WorldPartition.assertOwner();
        return (raceId >= 1) && (raceId <= history.size()) ? history.get(raceId - 1) : null;
    }

    /** The last {@code count} races, newest first. */
    public List<HistoryInfo> getRecentHistory(int count) {
        WorldPartition.assertOwner();
        final List<HistoryInfo> recent = new ArrayList<>(Math.min(count, history.size()));
        for (int i = history.size() - 1; i >= Math.max(0, history.size() - count); i--) {
            recent.add(history.get(i));
        }
        return recent;
    }

    public List<Double> getOdds() {
        WorldPartition.assertOwner();
        return List.copyOf(odds);
    }

    public int getRaceNumber() {
        WorldPartition.assertOwner();
        return raceNumber;
    }

    public RaceState getCurrentRaceState() {
        WorldPartition.assertOwner();
        return currentRaceState;
    }

    public Npc[] getMonsters() {
        WorldPartition.assertOwner();
        return monsters.clone();
    }

    public void load() {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALLOW_RACE) {
            return;
        }

        loadHistory();

        loadBets();

        for (int i = 31003; i < 31027; i++) {
            npcTemplates.add(i);
        }

        WorldPartition.loop().scheduleAtFixedRate(new Announcement(), 0, 1000, TimeUnit.MILLISECONDS);
    }

    public static class HistoryInfo {
        @Getter
        private final int raceId;

        @Getter
        @Setter
        private int first;

        @Getter
        @Setter
        private int second;

        @Getter
        @Setter
        private double oddRate;

        public HistoryInfo(int raceId, int first, int second, double oddRate) {
            this.raceId = raceId;
            this.first = first;
            this.second = second;
            this.oddRate = oddRate;
        }
    }

    private class Announcement implements Runnable {
        public Announcement() {}

        @Override
        public void run() {
            if (finalCountdown > 1200) {
                finalCountdown = 0;
            }

            switch (finalCountdown) {
                case 0: {
                    newRace();
                    newSpeeds();

                    currentRaceState = RaceState.ACCEPTING_BETS;
                    racePacket = new MonRaceInfo(CODES[0][0], CODES[0][1], monsters, speeds);

                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.TICKETS_ARE_NOW_AVAILABLE_FOR_MONSTER_RACE_S1);
                    msg.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(racePacket);
                    broadcastToAllPlayersInDerbyZone(msg.build());
                    break;
                }
                case 30:
                case 60:
                case 90:
                case 120:
                case 150:
                case 180:
                case 210:
                case 240:
                case 270:
                case 330:
                case 360:
                case 390:
                case 420:
                case 450:
                case 480:
                case 510:
                case 540:
                case 570:
                case 630:
                case 660:
                case 690:
                case 720:
                case 750:
                case 780:
                case 810:
                case 870: {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.TICKETS_ARE_NOW_AVAILABLE_FOR_MONSTER_RACE_S1);
                    msg.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(msg.build());
                    break;
                }
                case 300: {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.NOW_SELLING_TICKETS_FOR_MONSTER_RACE_S1);
                    msg.number(raceNumber);
                    final MessageShownBuilder msg2 =
                            MessageShown.builder(MessageKey.TICKET_SALES_FOR_THE_MONSTER_RACE_WILL_END_IN_S1_MINUTE_S);
                    msg2.number(10);
                    broadcastToAllPlayersInDerbyZone(msg.build(), msg2.build());
                    break;
                }
                case 600: {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.NOW_SELLING_TICKETS_FOR_MONSTER_RACE_S1);
                    msg.number(raceNumber);
                    final MessageShownBuilder msg2 =
                            MessageShown.builder(MessageKey.TICKET_SALES_FOR_THE_MONSTER_RACE_WILL_END_IN_S1_MINUTE_S);
                    msg2.number(5);
                    broadcastToAllPlayersInDerbyZone(msg.build(), msg2.build());
                    break;
                }
                case 840: {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.NOW_SELLING_TICKETS_FOR_MONSTER_RACE_S1);
                    msg.number(raceNumber);
                    final MessageShownBuilder msg2 =
                            MessageShown.builder(MessageKey.TICKET_SALES_FOR_THE_MONSTER_RACE_WILL_END_IN_S1_MINUTE_S);
                    msg2.number(1);
                    broadcastToAllPlayersInDerbyZone(msg.build(), msg2.build());
                    break;
                }
                case 900: {
                    currentRaceState = RaceState.WAITING;

                    calculateOdds();

                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.TICKETS_ARE_NOW_AVAILABLE_FOR_MONSTER_RACE_S1);
                    msg.number(raceNumber);
                    final MessageShownBuilder msg2 = MessageShown.builder(
                            MessageKey.TICKETS_SALES_ARE_CLOSED_FOR_MONSTER_RACE_S1_ODDS_ARE_POSTED);
                    msg2.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(msg.build(), msg2.build());
                    break;
                }
                case 960:
                case 1020: {
                    final int minutes = (finalCountdown == 960) ? 2 : 1;
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.MONSTER_RACE_S2_WILL_BEGIN_IN_S1_MINUTE_S);
                    msg.number(minutes);
                    msg.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(msg.build());
                    break;
                }
                case 1050: {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.MONSTER_RACE_S1_WILL_BEGIN_IN_30_SECONDS);
                    msg.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(msg.build());
                    break;
                }
                case 1070: {
                    final MessageShownBuilder msg = MessageShown.builder(
                            MessageKey.MONSTER_RACE_S1_IS_ABOUT_TO_BEGIN_COUNTDOWN_IN_FIVE_SECONDS);
                    msg.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(msg.build());
                    break;
                }
                case 1075:
                case 1076:
                case 1077:
                case 1078:
                case 1079: {
                    final int seconds = 1080 - finalCountdown;
                    final MessageShownBuilder msg = MessageShown.builder(MessageKey.THE_RACE_WILL_BEGIN_IN_S1_SECOND_S);
                    msg.number(seconds);
                    broadcastToAllPlayersInDerbyZone(msg.build());
                    break;
                }
                case 1080: {
                    currentRaceState = RaceState.STARTING_RACE;
                    racePacket = new MonRaceInfo(CODES[1][0], CODES[1][1], monsters, speeds);
                    broadcastToAllPlayersInDerbyZone(MessageShown.of(MessageKey.THEY_RE_OFF));
                    broadcastToAllPlayersInDerbyZone(SOUND_1, SOUND_2);
                    broadcastToAllPlayersInDerbyZone(racePacket);
                    break;
                }
                case 1085: {
                    racePacket = new MonRaceInfo(CODES[2][0], CODES[2][1], monsters, speeds);

                    broadcastToAllPlayersInDerbyZone(racePacket);
                    break;
                }
                case 1115: {
                    currentRaceState = RaceState.RACE_END;

                    final HistoryInfo info = history.get(history.size() - 1);
                    info.setFirst(firstPlace);
                    info.setSecond(secondPlace);
                    info.setOddRate(odds.get(firstPlace));

                    saveHistory(info);
                    clearBets();

                    final MessageShownBuilder msg = MessageShown.builder(
                            MessageKey
                                    .FIRST_PRIZE_GOES_TO_THE_PLAYER_IN_LANE_S1_SECOND_PRIZE_GOES_TO_THE_PLAYER_IN_LANE_S2);
                    msg.number(firstPlace + 1);
                    msg.number(secondPlace + 1);
                    final MessageShownBuilder msg2 = MessageShown.builder(MessageKey.MONSTER_RACE_S1_IS_FINISHED);
                    msg2.number(raceNumber);
                    broadcastToAllPlayersInDerbyZone(msg.build(), msg2.build());
                    raceNumber++;
                    break;
                }
                case 1140: {
                    broadcastToAllPlayersInDerbyZone(
                            new DeleteObject(monsters[0]),
                            new DeleteObject(monsters[1]),
                            new DeleteObject(monsters[2]),
                            new DeleteObject(monsters[3]),
                            new DeleteObject(monsters[4]),
                            new DeleteObject(monsters[5]),
                            new DeleteObject(monsters[6]),
                            new DeleteObject(monsters[7]));
                    break;
                }
            }

            finalCountdown += 1;
        }
    }

    public void newRace() {
        WorldPartition.assertOwner();
        history.add(new HistoryInfo(raceNumber, 0, 0, 0));

        Collections.shuffle(npcTemplates, ClockBridge.random());

        for (int i = 0; i < 8; i++) {
            try {
                final NpcTemplate template = NpcData.getInstance().getTemplate(npcTemplates.get(i));
                monsters[i] = (Npc) Class.forName("app.l2nx.highfive.entity.actor.instance." + template.getType())
                        .getConstructors()[0]
                        .newInstance(template);
            } catch (Exception e) {
                log.warn("newRace: ", e);
            }
        }
    }

    public void newSpeeds() {
        WorldPartition.assertOwner();
        speeds = new int[8][20];

        int total = 0;
        int winnerDistance = 0;
        int secondDistance = 0;

        for (int i = 0; i < 8; i++) {
            total = 0;

            for (int j = 0; j < 20; j++) {
                if (j == 19) {
                    speeds[i][j] = 100;
                } else {
                    speeds[i][j] = ClockBridge.random().nextInt(60) + 65;
                }

                total += speeds[i][j];
            }

            if (total >= winnerDistance) {
                secondPlace = firstPlace;

                secondDistance = winnerDistance;

                firstPlace = i;

                winnerDistance = total;
            } else if (total >= secondDistance) {
                secondPlace = i;

                secondDistance = total;
            }
        }
    }

    /** Also sets raceNumber from the latest loaded record. */
    @StartupPass
    protected void loadHistory() {
        try {
            for (MonsterRaceResult row : monsterRaceRepository.findResults()) {
                history.add(new HistoryInfo(row.raceId(), row.first(), row.second(), row.oddRate()));
                raceNumber++;
            }
        } catch (DataAccessException e) {
            log.warn("MonsterRace: Can't load history: {}", e.getMessage(), e);
        }

        log.info("MonsterRace: loaded {} records, currently on race #{}", history.size(), raceNumber);
    }

    /** Results are only added: the write runs off the loop and is tried again until it commits, keyed by the race. */
    protected void saveHistory(HistoryInfo history) {
        final MonsterRaceResult result = MonsterRaceResult.builder()
                .raceId(history.getRaceId())
                .first(history.getFirst())
                .second(history.getSecond())
                .oddRate(history.getOddRate())
                .build();
        queries.runUntilCommitted(
                "Monster race result " + result.raceId(),
                () -> {
                    monsterRaceRepository.saveResult(result);
                    return result;
                },
                WorldPartition::offer,
                _ -> {});
    }

    /** Reads the bets once at startup; the rows read are the first saved-rows of the aggregate. */
    @StartupPass
    protected void loadBets() {
        // Every lane needs a key for the odds, also one nobody has bet on yet.
        for (int lane = 1; lane <= LANES; lane++) {
            betsPerLane.put(lane, 0L);
        }

        final List<MonsterRaceBet> stored = betRepository.findAll();
        stored.forEach(bet -> betsPerLane.put(bet.lane(), bet.betTotal()));
        WorldPartition.writeBehind()
                .register(new MonsterRaceAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "monster_race_bets",
                                stored,
                                this::betRows,
                                MonsterRaceBet::lane,
                                new TemplatePartWriter<>(template),
                                betRepository::findAll))));
    }

    public List<MonsterRaceBet> betRows() {
        WorldPartition.assertOwner();
        final List<MonsterRaceBet> rows = new ArrayList<>();
        for (Int2LongMap.Entry entry : betsPerLane.int2LongEntrySet()) {
            if (entry.getLongValue() > 0) {
                rows.add(new MonsterRaceBet(entry.getIntKey(), entry.getLongValue()));
            }
        }
        return rows;
    }

    protected void clearBets() {
        for (Int2LongMap.Entry entry : betsPerLane.int2LongEntrySet()) {
            entry.setValue(0L);
        }
    }

    /** The bet is a state the ticket buys: inside its move it commits with the price. */
    public void setBetOnLane(int lane, long amount) {
        WorldPartition.assertOwner();
        final long sum = betsPerLane.get(lane) + amount;

        betsPerLane.put(lane, sum);
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    protected void calculateOdds() {
        odds.clear();

        final Int2LongMap sortedLanes = new Int2LongAVLTreeMap(betsPerLane);

        long sumOfAllLanes = 0;
        for (Int2LongMap.Entry lane : sortedLanes.int2LongEntrySet()) {
            sumOfAllLanes += lane.getLongValue();
        }

        for (Int2LongMap.Entry lane : sortedLanes.int2LongEntrySet()) {
            final long amount = lane.getLongValue();
            odds.add((amount == 0) ? 0D : Math.max(1.25, (sumOfAllLanes * 0.7) / amount));
        }
    }

    private static void broadcastToAllPlayersInDerbyZone(ViewEvent... events) {
        for (ViewEvent event : events) {
            for (ZoneType zone : ZoneManager.getInstance().getAllZones(DerbyTrackZone.class)) {
                zone.tell(event);
            }
        }
    }

    private <T extends ZoneType> void broadcastToAllPlayersInDerbyZone(ServerPacket... packets) {
        for (ServerPacket packet : packets) {
            for (ZoneType zone : ZoneManager.getInstance().getAllZones(DerbyTrackZone.class)) {
                packet.sendToAll(zone.getCharactersInside());
            }
        }
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static MonsterRaceManager getInstance() {
        WorldPartition.assertOwner();
        final MonsterRaceManager current = instance;
        if (current == null) {
            throw new IllegalStateException("MonsterRaceManager is used before the Spring context created it.");
        }
        return current;
    }
}
