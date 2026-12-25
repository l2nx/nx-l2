/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.mechanics.olympiad;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleSnapshotRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadPassesRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadStatusRepository;
import app.l2nx.highfive.repository.olympiad.model.OlympiadFight;
import app.l2nx.highfive.repository.olympiad.model.OlympiadNoble;
import app.l2nx.highfive.repository.olympiad.model.OlympiadNobleSnapshot;
import app.l2nx.highfive.repository.olympiad.model.OlympiadPasses;
import app.l2nx.highfive.repository.olympiad.model.OlympiadPeriod;
import app.l2nx.highfive.repository.olympiad.model.OlympiadStatus;
import app.l2nx.highfive.util.StatSet;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BinaryOperator;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author godson
 */
@Slf4j
@Component
@SingleWriter
public class Olympiad extends ListenersContainer implements CharacterRowHolder {
    private static final UUID AGGREGATE_ID = AggregateIds.named(OlympiadAggregate.TYPE);
    private static final UUID PASSES_ID = AggregateIds.named(OlympiadPassesAggregate.TYPE);

    private static Olympiad instance;

    private static final Logger OLYMPIAD_LOG = LoggerFactory.getLogger("olympiad");

    private final Map<Integer, StatSet> nobleStats = new LinkedHashMap<>();
    final List<StatSet> heroesToBe = new ArrayList<>();

    // Of the last cycle: the end of the next one replaces what nobody took.
    private final Map<Integer, Long> unclaimedPasses = new LinkedHashMap<>();
    // The nobles as the last period ended, keyed like nobleStats.
    private final Map<Integer, StatSet> snapshot = new LinkedHashMap<>();

    public static final String OLYMPIAD_HTML_PATH = "data/html/olympiad/";

    private static final long BATTLE_END_POLL_MILLIS = 60000;

    private static final int[] HERO_IDS = {
        88, 89, 90, 91, 92, 93, 94, 95, 96, 97, 98, 99, 100, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 111, 112,
        113, 114, 115, 116, 117, 118, 131, 132, 133, 134
    };

    public static final String CHAR_ID = "charId";
    public static final String CLASS_ID = "class_id";
    public static final String CHAR_NAME = "char_name";
    public static final String POINTS = "olympiad_points";
    public static final String COMP_DONE = "competitions_done";
    public static final String COMP_WON = "competitions_won";
    public static final String COMP_LOST = "competitions_lost";
    public static final String COMP_DRAWN = "competitions_drawn";
    public static final String COMP_DONE_WEEK = "competitions_done_week";
    public static final String COMP_DONE_WEEK_CLASSED = "competitions_done_week_classed";
    public static final String COMP_DONE_WEEK_NON_CLASSED = "competitions_done_week_non_classed";
    public static final String COMP_DONE_WEEK_TEAM = "competitions_done_week_team";

    // Points, then matches, then wins: the order of the rankings, the leaderboard and the hero of a class.
    private static final Comparator<StatSet> RANKING = Comparator.<StatSet>comparingInt(noble -> noble.getInt(POINTS))
            .thenComparingInt(noble -> noble.getInt(COMP_DONE))
            .thenComparingInt(noble -> noble.getInt(COMP_WON))
            .reversed();

    protected long olympiadEnd;
    protected long validationEnd;

    /** 0 = competition period, 1 = validation period. */
    protected int period;

    protected long nextWeeklyChange;

    protected int currentCycle;

    private long compEnd;
    private Calendar compStart;
    protected boolean inCompPeriod;
    protected ScheduledFuture<?> scheduledCompStart;
    protected ScheduledFuture<?> scheduledCompEnd;
    protected ScheduledFuture<?> scheduledOlympiadEnd;
    protected ScheduledFuture<?> scheduledWeeklyTask;
    protected ScheduledFuture<?> scheduledValdationTask;
    protected ScheduledFuture<?> gameManager = null;
    protected ScheduledFuture<?> gameAnnouncer = null;

    private final OlympiadStatusRepository statusRepository;
    private final OlympiadNobleRepository nobleRepository;
    private final OlympiadNobleSnapshotRepository snapshotRepository;
    private final OlympiadFightRepository fightRepository;
    private final OlympiadPassesRepository passesRepository;
    private final BackgroundQueries queries;
    private final JdbcAggregateOperations template;

    public Olympiad(
            OlympiadStatusRepository statusRepository,
            OlympiadNobleRepository nobleRepository,
            OlympiadNobleSnapshotRepository snapshotRepository,
            OlympiadFightRepository fightRepository,
            OlympiadPassesRepository passesRepository,
            BackgroundQueries queries,
            JdbcAggregateOperations template) {
        this.statusRepository = statusRepository;
        this.nobleRepository = nobleRepository;
        this.snapshotRepository = snapshotRepository;
        this.fightRepository = fightRepository;
        this.passesRepository = passesRepository;
        this.queries = queries;
        this.template = template;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        if (GameSettings.OLYMPIAD.get().enabled()) {
            loadData();
            AntiFeedManager.getInstance().registerEvent(AntiFeedManager.OLYMPIAD_ID);

            if (period == 0) {
                if (olympiadEnd <= ClockBridge.wallMillis()) {
                    // The server was off when it was due.
                    new OlympiadEndTask(heroesToBe).run();
                } else {
                    init();
                }
            }
        } else {
            log.info("Disabled.");
        }
    }

    /** Reads the olympiad once; the rows read are the first saved-rows of the aggregate. */
    @StartupPass
    private void loadData() {
        nobleStats.clear();
        snapshot.clear();
        unclaimedPasses.clear();
        final List<OlympiadStatus> storedStatus = statusRepository.findAll();
        final List<OlympiadNoble> storedNobles = nobleRepository.findAll();
        final List<OlympiadNobleSnapshot> storedSnapshot = snapshotRepository.findAll();
        final List<OlympiadPasses> storedPasses = passesRepository.findAll();
        if (storedStatus.isEmpty()) {
            currentCycle = 1;
            period = 0;
            olympiadEnd = 0;
            validationEnd = 0;
            nextWeeklyChange = 0;
        } else {
            final OlympiadStatus status = storedStatus.getFirst();
            currentCycle = status.currentCycle();
            period = status.period().ordinal();
            olympiadEnd = epochMillisOrZero(status.olympiadEndsAt());
            validationEnd = epochMillisOrZero(status.validationEndsAt());
            nextWeeklyChange = epochMillisOrZero(status.nextWeeklyChangeAt());
        }

        for (OlympiadNoble noble : storedNobles) {
            final StatSet statData = new StatSet();
            final int objectId = IdManager.getInstance().handleOf(noble.characterId());
            statData.set(CLASS_ID, noble.classId());
            statData.set(CHAR_NAME, CharInfoTable.getInstance().getNameById(objectId));
            final int compDone = noble.competitionsDone();
            statData.set(
                    POINTS,
                    Math.clamp(
                            noble.olympiadPoints(),
                            0,
                            (GameSettings.OLYMPIAD.get().points().maxPerMatch() * compDone)
                                    + (GameSettings.OLYMPIAD.get().points().weekly() * 4)));
            statData.set(COMP_DONE, compDone);
            statData.set(COMP_WON, noble.competitionsWon());
            statData.set(COMP_LOST, noble.competitionsLost());
            statData.set(COMP_DRAWN, noble.competitionsDrawn());
            statData.set(COMP_DONE_WEEK, noble.competitionsDoneWeek());
            statData.set(COMP_DONE_WEEK_CLASSED, noble.competitionsDoneWeekClassed());
            statData.set(COMP_DONE_WEEK_NON_CLASSED, noble.competitionsDoneWeekNonClassed());
            statData.set(COMP_DONE_WEEK_TEAM, noble.competitionsDoneWeekTeam());
            addNobleStats(objectId, statData);
        }

        for (OlympiadNobleSnapshot noble : storedSnapshot) {
            final StatSet statData = new StatSet();
            statData.set(CLASS_ID, noble.classId());
            statData.set(POINTS, noble.olympiadPoints());
            statData.set(COMP_DONE, noble.competitionsDone());
            statData.set(COMP_WON, noble.competitionsWon());
            statData.set(COMP_LOST, noble.competitionsLost());
            statData.set(COMP_DRAWN, noble.competitionsDrawn());
            snapshot.put(IdManager.getInstance().handleOf(noble.characterId()), statData);
        }

        for (OlympiadPasses owed : storedPasses) {
            unclaimedPasses.put(IdManager.getInstance().handleOf(owed.characterId()), owed.passes());
        }

        WorldPartition.writeBehind()
                .register(new OlympiadAggregate(
                        AGGREGATE_ID,
                        List.of(
                                AggregatePart.keyed(
                                        "olympiad_status",
                                        storedStatus,
                                        this::statusRows,
                                        OlympiadStatus::id,
                                        new TemplatePartWriter<>(template),
                                        statusRepository::findAll),
                                AggregatePart.keyed(
                                        "olympiad_nobles",
                                        storedNobles,
                                        this::nobleRows,
                                        OlympiadNoble::characterId,
                                        new TemplatePartWriter<>(template),
                                        nobleRepository::findAll),
                                AggregatePart.keyed(
                                        "olympiad_nobles_eom",
                                        storedSnapshot,
                                        this::snapshotRows,
                                        OlympiadNobleSnapshot::characterId,
                                        new TemplatePartWriter<>(template),
                                        snapshotRepository::findAll))));
        WorldPartition.writeBehind()
                .register(new OlympiadPassesAggregate(
                        PASSES_ID,
                        List.of(AggregatePart.keyed(
                                "olympiad_passes",
                                storedPasses,
                                this::passesRows,
                                OlympiadPasses::characterId,
                                new TemplatePartWriter<>(template),
                                passesRepository::findAll))));

        final long currentTime = ClockBridge.wallMillis();
        switch (period) {
            case 0: {
                if (olympiadEnd == 0) {
                    setNewOlympiadEnd();
                } else if (olympiadEnd > currentTime) {
                    scheduleWeeklyChange();
                }
                break;
            }
            case 1: {
                if (validationEnd > currentTime) {
                    scheduledValdationTask = WorldPartition.loop()
                            .schedule(new ValidationEndTask(), getMillisToValidationEnd(), TimeUnit.MILLISECONDS);
                } else {
                    currentCycle++;
                    period = 0;
                    deleteNobles();
                    setNewOlympiadEnd();
                }
                break;
            }
            default: {
                log.warn("Olympiad System: Omg something went wrong in loading!! Period = {}", period);
                return;
            }
        }

        log.info("Olympiad System: Loading....");
        if (period == 0) {
            log.info("Olympiad System: Currently in Olympiad Period");
        } else {
            log.info("Olympiad System: Currently in Validation Period");
        }

        long milliToEnd;
        if (period == 0) {
            milliToEnd = getMillisToOlympiadEnd();
        } else {
            milliToEnd = getMillisToValidationEnd();
        }

        final double numSecs = (milliToEnd / 1000) % 60;
        double countDown = ((milliToEnd / 1000.) - numSecs) / 60;
        final int numMins = (int) (countDown % 60);
        countDown = (countDown - numMins) / 60;
        final int numHours = (int) (countDown % 24);
        final int numDays = (int) ((countDown - numHours) / 24);

        log.info("Olympiad System: {} days, {} hours and {} mins until period ends.", numDays, numHours, numMins);

        if (period == 0) {
            milliToEnd = getMillisToWeekChange();
            final double numSecs2 = (milliToEnd / 1000) % 60;
            double countDown2 = ((milliToEnd / 1000.) - numSecs2) / 60;
            final int numMins2 = (int) (countDown % 60);
            countDown2 = (countDown2 - numMins) / 60;
            final int numHours2 = (int) (countDown2 % 24);
            final int numDays2 = (int) ((countDown2 - numHours) / 24);

            log.info(
                    "Olympiad System: Next weekly change is in {} days, {} hours and {} mins.",
                    numDays2,
                    numHours2,
                    numMins2);
        }

        log.info("Olympiad System: Loaded {} Nobles", nobleStats.size());
    }

    /**
     * Turns the points of the period that ended into passes, once. They are saved in one commit with the end of the
     * period, so a server that dies meanwhile has either ended it for everybody or for nobody.
     */
    void settlePasses() {
        final List<Integer> ranked = snapshot.entrySet().stream()
                .filter(noble -> noble.getValue().getInt(COMP_DONE)
                        >= GameSettings.OLYMPIAD.get().passes().minMatches())
                .sorted(Entry.comparingByValue(RANKING))
                .map(Entry::getKey)
                .toList();
        // With fewer than fifty the best one alone has the first rank, and each other border moves by one.
        final int first = (int) Math.round(ranked.size() * 0.01);
        final int shift = first == 0 ? 1 : 0;
        final int second = (int) Math.round(ranked.size() * 0.10) + shift;
        final int third = (int) Math.round(ranked.size() * 0.25) + shift;
        final int fourth = (int) Math.round(ranked.size() * 0.50) + shift;
        for (int i = 0; i < ranked.size(); i++) {
            final int place = i + 1;
            final int points;
            if (place <= (first + shift)) {
                points = GameSettings.OLYMPIAD.get().passes().rank1();
            } else if (place <= second) {
                points = GameSettings.OLYMPIAD.get().passes().rank2();
            } else if (place <= third) {
                points = GameSettings.OLYMPIAD.get().passes().rank3();
            } else if (place <= fourth) {
                points = GameSettings.OLYMPIAD.get().passes().rank4();
            } else {
                points = GameSettings.OLYMPIAD.get().passes().rank5();
            }
            settlePasses(ranked.get(i), points);
        }
    }

    private void settlePasses(int nobleId, int rankPoints) {
        final StatSet noble = nobleStats.get(nobleId);
        if ((noble == null) || (noble.getInt(POINTS) == 0)) {
            return;
        }

        final Hero heroes = Hero.getInstance();
        final int heroPoints = heroes.isHero(nobleId) || heroes.isUnclaimedHero(nobleId)
                ? GameSettings.OLYMPIAD.get().passes().hero()
                : 0;
        final long points = rankPoints + heroPoints + (noble.getInt(COMP_WON) > 0 ? 10 : 5);
        noble.set(POINTS, 0);
        if ((points * GameSettings.OLYMPIAD.get().passes().perPoint()) > 0) {
            unclaimedPasses.put(
                    nobleId, points * GameSettings.OLYMPIAD.get().passes().perPoint());
        }
    }

    public boolean hasUnclaimedPasses(Player player) {
        WorldPartition.assertOwner();
        return unclaimedPasses.containsKey(player.getObjectId());
    }

    /** What was owed and the item it becomes commit together. */
    public void claimPasses(Player player) {
        WorldPartition.assertOwner();
        WorldPartition.writeBehind().move(() -> {
            final Long passes = unclaimedPasses.remove(player.getObjectId());
            if (passes != null) {
                WorldPartition.writeBehind().join(PASSES_ID);
                WorldPartition.writeBehind().join(player.getCharacterId());
                Items.grant(
                        ItemProcessType.REWARD,
                        player,
                        GameSettings.OLYMPIAD.get().passes().item(),
                        passes,
                        player);
            }
        });
    }

    protected void init() {
        if (period == 1) {
            return;
        }

        compStart = ClockBridge.calendar();
        if (GameSettings.OLYMPIAD.get().ownPeriod().enabled()) {
            final int currentDay = compStart.get(Calendar.DAY_OF_WEEK);
            boolean dayFound = false;
            int dayCounter = 0;
            for (int i = currentDay; i < 8; i++) {
                if (isCompetitionDay(i)) {
                    dayFound = true;
                    break;
                }

                dayCounter++;
            }

            if (!dayFound) {
                for (int i = 1; i < 8; i++) {
                    if (isCompetitionDay(i)) {
                        break;
                    }

                    dayCounter++;
                }
            }

            if (dayCounter > 0) {
                compStart.add(Calendar.DAY_OF_MONTH, dayCounter);
            }
        }

        compStart.set(
                Calendar.HOUR_OF_DAY,
                GameSettings.OLYMPIAD.get().schedule().start().getHour());
        compStart.set(
                Calendar.MINUTE, GameSettings.OLYMPIAD.get().schedule().start().getMinute());
        compEnd = compStart.getTimeInMillis()
                + GameSettings.OLYMPIAD.get().schedule().length().toMillis();

        if (scheduledOlympiadEnd != null) {
            scheduledOlympiadEnd.cancel(true);
        }

        scheduledOlympiadEnd = WorldPartition.loop()
                .schedule(new OlympiadEndTask(heroesToBe), getMillisToOlympiadEnd(), TimeUnit.MILLISECONDS);

        updateCompStatus();
    }

    protected class OlympiadEndTask implements Runnable {
        private final List<StatSet> herosToBe;

        public OlympiadEndTask(List<StatSet> herosToBe) {
            this.herosToBe = herosToBe;
        }

        /** The end, the heroes and the passes commit together: a repeated end would count a hero twice. */
        @Override
        public void run() {
            WorldPartition.writeBehind().move(this::end);
        }

        private void end() {
            WorldPartition.writeBehind().join(AGGREGATE_ID);
            WorldPartition.writeBehind().join(PASSES_ID);
            final MessageShownBuilder sm =
                    MessageShown.builder(MessageKey.ROUND_S1_OF_THE_GRAND_OLYMPIAD_GAMES_HAS_NOW_ENDED);
            sm.number(currentCycle);

            World.broadcastToAllOnlinePlayers(sm.build());

            if (scheduledWeeklyTask != null) {
                scheduledWeeklyTask.cancel(true);
            }

            period = 1;
            sortHerosToBe();
            Hero.getInstance().resetData();
            Hero.getInstance().computeNewHeroes(herosToBe);

            updateMonthlyData();

            final Calendar validationEnd = ClockBridge.calendar();
            Olympiad.this.validationEnd = validationEnd.getTimeInMillis()
                    + GameSettings.OLYMPIAD.get().schedule().validation().toMillis();

            settlePasses();
            scheduledValdationTask = WorldPartition.loop()
                    .schedule(new ValidationEndTask(), getMillisToValidationEnd(), TimeUnit.MILLISECONDS);
        }
    }

    protected class ValidationEndTask implements Runnable {
        @Override
        public void run() {
            World.broadcastToAllOnlinePlayers(ServerLineShown.announcement(ServerText.OLYMPIAD_VALIDATION_ENDED));
            period = 0;
            currentCycle++;
            deleteNobles();
            setNewOlympiadEnd();
            init();
        }
    }

    StatSet getNobleStats(int playerId) {
        return nobleStats.get(playerId);
    }

    private void updateCompStatus() {
        final long milliToStart = getMillisToCompBegin();
        final double numSecs = (milliToStart / 1000) % 60;
        double countDown = ((milliToStart / 1000.) - numSecs) / 60;
        final int numMins = (int) (countDown % 60);
        countDown = (countDown - numMins) / 60;
        final int numHours = (int) (countDown % 24);
        final int numDays = (int) ((countDown - numHours) / 24);
        log.info(
                "Olympiad System: Competition Period Starts in {} days, {} hours and {} mins.",
                numDays,
                numHours,
                numMins);
        log.info("Olympiad System: Event starts/started: {}", compStart.getTime());

        scheduledCompStart = WorldPartition.loop()
                .schedule(
                        () -> {
                            if (isOlympiadEnd()) {
                                return;
                            }

                            inCompPeriod = true;

                            World.broadcastToAllOnlinePlayers(
                                    MessageShown.of(
                                            MessageKey
                                                    .SHARPEN_YOUR_SWORDS_TIGHTEN_THE_STITCHING_IN_YOUR_ARMOR_AND_MAKE_HASTE_TO_A_GRAND_OLYMPIAD_MANAGER_BATTLES_IN_THE_GRAND_OLYMPIAD_GAMES_ARE_NOW_TAKING_PLACE));
                            log.info("Olympiad System: Olympiad Games have started.");
                            OLYMPIAD_LOG.info("Result,Player1,Player2,Player1 HP,Player2 HP,Player1 Damage,Player2"
                                    + " Damage,Points,Classed");

                            gameManager = WorldPartition.loop()
                                    .scheduleAtFixedRate(
                                            OlympiadGameManager.getInstance(), 30000, 30000, TimeUnit.MILLISECONDS);
                            if (GameSettings.OLYMPIAD.get().match().announced()) {
                                gameAnnouncer = WorldPartition.loop()
                                        .scheduleAtFixedRate(
                                                new OlympiadAnnouncer(), 30000, 500, TimeUnit.MILLISECONDS);
                            }

                            final long regEnd = getMillisToCompEnd() - 600000;
                            if (regEnd > 0) {
                                WorldPartition.loop()
                                        .schedule(
                                                () -> World.broadcastToAllOnlinePlayers(MessageShown.of(
                                                        MessageKey.THE_GRAND_OLYMPIAD_REGISTRATION_PERIOD_HAS_ENDED)),
                                                regEnd,
                                                TimeUnit.MILLISECONDS);
                            }

                            scheduledCompEnd = WorldPartition.loop()
                                    .schedule(this::endCompetition, getMillisToCompEnd(), TimeUnit.MILLISECONDS);
                        },
                        getMillisToCompBegin(),
                        TimeUnit.MILLISECONDS);
    }

    private void endCompetition() {
        if (isOlympiadEnd()) {
            return;
        }

        inCompPeriod = false;
        World.broadcastToAllOnlinePlayers(
                MessageShown.of(
                        MessageKey
                                .MUCH_CARNAGE_HAS_BEEN_LEFT_FOR_THE_CLEANUP_CREW_OF_THE_OLYMPIAD_STADIUM_BATTLES_IN_THE_GRAND_OLYMPIAD_GAMES_ARE_NOW_OVER));
        log.info("Olympiad System: Olympiad games have ended.");
        closeCompetition();
    }

    // Battles still running keep the game manager: it is polled each minute until they end.
    private void closeCompetition() {
        if (OlympiadGameManager.getInstance().isBattleStarted()) {
            scheduledCompEnd = WorldPartition.loop()
                    .schedule(this::closeCompetition, BATTLE_END_POLL_MILLIS, TimeUnit.MILLISECONDS);
            return;
        }

        if (gameManager != null) {
            gameManager.cancel(false);
            gameManager = null;
        }

        if (gameAnnouncer != null) {
            gameAnnouncer.cancel(false);
            gameAnnouncer = null;
        }

        // On an evening without a match the game manager has not done it, and nobody waits until the next one.
        OlympiadManager.getInstance().clearRegistered();
        init();
    }

    public long getMillisToOlympiadEnd() {
        WorldPartition.assertOwner();
        return olympiadEnd - ClockBridge.wallMillis();
    }

    /** @return false when the cycle has ended already: its points are passes by now and would choose other heroes */
    public boolean manualSelectHeroes() {
        WorldPartition.assertOwner();
        if (period != 0) {
            return false;
        }
        if (scheduledOlympiadEnd != null) {
            scheduledOlympiadEnd.cancel(true);
        }

        scheduledOlympiadEnd =
                WorldPartition.loop().schedule(new OlympiadEndTask(heroesToBe), 0, TimeUnit.MILLISECONDS);
        return true;
    }

    protected long getMillisToValidationEnd() {
        final long currentTime = ClockBridge.wallMillis();
        if (validationEnd > currentTime) {
            return validationEnd - currentTime;
        }

        return 10;
    }

    public boolean isOlympiadEnd() {
        WorldPartition.assertOwner();
        return period != 0;
    }

    protected void setNewOlympiadEnd() {
        final MessageShownBuilder sm =
                MessageShown.builder(MessageKey.ROUND_S1_OF_THE_GRAND_OLYMPIAD_GAMES_HAS_STARTED);
        sm.number(currentCycle);
        World.broadcastToAllOnlinePlayers(sm.build());

        if (!GameSettings.OLYMPIAD.get().ownPeriod().enabled()) {
            final Calendar currentTime = ClockBridge.calendar();
            currentTime.add(Calendar.MONTH, 1);
            currentTime.set(Calendar.DAY_OF_MONTH, 1);
            currentTime.set(Calendar.AM_PM, Calendar.AM);
            currentTime.set(Calendar.HOUR_OF_DAY, 12);
            currentTime.set(Calendar.MINUTE, 0);
            currentTime.set(Calendar.SECOND, 0);
            olympiadEnd = currentTime.getTimeInMillis();

            final Calendar nextChange = ClockBridge.calendar();
            nextWeeklyChange = nextChange.getTimeInMillis()
                    + GameSettings.OLYMPIAD.get().schedule().week().toMillis();
        } else {
            final Calendar currentTime = ClockBridge.calendar();
            currentTime.set(Calendar.AM_PM, Calendar.AM);
            currentTime.set(Calendar.HOUR_OF_DAY, 12);
            currentTime.set(Calendar.MINUTE, 0);
            currentTime.set(Calendar.SECOND, 0);

            final Calendar nextChange = ClockBridge.calendar();

            switch (GameSettings.OLYMPIAD.get().ownPeriod().unit()) {
                case DAY: {
                    currentTime.add(
                            Calendar.DAY_OF_MONTH,
                            GameSettings.OLYMPIAD.get().ownPeriod().count());
                    currentTime.add(Calendar.DAY_OF_MONTH, -1); // last day is for validation

                    if (GameSettings.OLYMPIAD.get().ownPeriod().count() >= 14) {
                        nextWeeklyChange = nextChange.getTimeInMillis()
                                + GameSettings.OLYMPIAD.get().schedule().week().toMillis();
                    } else {
                        nextWeeklyChange = nextChange.getTimeInMillis()
                                + (GameSettings.OLYMPIAD.get().schedule().week().toMillis() / 2);
                    }
                    break;
                }
                case WEEK: {
                    currentTime.add(
                            Calendar.WEEK_OF_MONTH,
                            GameSettings.OLYMPIAD.get().ownPeriod().count());
                    currentTime.add(Calendar.DAY_OF_MONTH, -1);

                    if (GameSettings.OLYMPIAD.get().ownPeriod().count() > 1) {
                        nextWeeklyChange = nextChange.getTimeInMillis()
                                + GameSettings.OLYMPIAD.get().schedule().week().toMillis();
                    } else {
                        nextWeeklyChange = nextChange.getTimeInMillis()
                                + (GameSettings.OLYMPIAD.get().schedule().week().toMillis() / 2);
                    }
                    break;
                }
                case MONTH: {
                    currentTime.add(
                            Calendar.MONTH,
                            GameSettings.OLYMPIAD.get().ownPeriod().count());
                    currentTime.add(Calendar.DAY_OF_MONTH, -1);

                    nextWeeklyChange = nextChange.getTimeInMillis()
                            + GameSettings.OLYMPIAD.get().schedule().week().toMillis();
                    break;
                }
            }

            olympiadEnd = currentTime.getTimeInMillis();
        }

        scheduleWeeklyChange();
    }

    public boolean inCompPeriod() {
        WorldPartition.assertOwner();
        return inCompPeriod;
    }

    public int getPeriod() {
        WorldPartition.assertOwner();
        return period;
    }

    public int getCurrentCycle() {
        WorldPartition.assertOwner();
        return currentCycle;
    }

    private long getMillisToCompBegin() {
        final long currentTime = ClockBridge.wallMillis();
        if ((compStart.getTimeInMillis() < currentTime) && (compEnd > currentTime)) {
            return 10;
        }

        if (compStart.getTimeInMillis() > currentTime) {
            return compStart.getTimeInMillis() - currentTime;
        }

        return setNewCompBegin();
    }

    /** @param day of a {@link Calendar}, whose week begins on Sunday */
    private static boolean isCompetitionDay(int day) {
        return GameSettings.OLYMPIAD
                .get()
                .ownPeriod()
                .days()
                .contains(day == Calendar.SUNDAY ? DayOfWeek.SUNDAY : DayOfWeek.of(day - 1));
    }

    private long setNewCompBegin() {
        compStart = ClockBridge.calendar();

        int currentDay = compStart.get(Calendar.DAY_OF_WEEK);
        compStart.set(
                Calendar.HOUR_OF_DAY,
                GameSettings.OLYMPIAD.get().schedule().start().getHour());
        compStart.set(
                Calendar.MINUTE, GameSettings.OLYMPIAD.get().schedule().start().getMinute());

        if (currentDay == compStart.get(Calendar.DAY_OF_WEEK)) {
            if (currentDay == Calendar.SATURDAY) {
                currentDay = Calendar.SUNDAY;
            } else {
                currentDay++;
            }
        }

        if (GameSettings.OLYMPIAD.get().ownPeriod().enabled()) {
            boolean dayFound = false;
            int dayCounter = 0;
            for (int i = currentDay; i < 8; i++) {
                if (isCompetitionDay(i)) {
                    dayFound = true;
                    break;
                }

                dayCounter++;
            }

            if (!dayFound) {
                for (int i = 1; i < 8; i++) {
                    if (isCompetitionDay(i)) {
                        break;
                    }

                    dayCounter++;
                }
            }

            if (dayCounter > 0) {
                compStart.add(Calendar.DAY_OF_MONTH, dayCounter);
            }
        }

        compStart.add(Calendar.HOUR_OF_DAY, 24);
        compEnd = compStart.getTimeInMillis()
                + GameSettings.OLYMPIAD.get().schedule().length().toMillis();

        log.info("Olympiad System: New Schedule @ {}", compStart.getTime());

        return compStart.getTimeInMillis() - ClockBridge.wallMillis();
    }

    protected long getMillisToCompEnd() {
        return compEnd - ClockBridge.wallMillis();
    }

    public long getMillisToWeekChange() {
        WorldPartition.assertOwner();
        final long currentTime = ClockBridge.wallMillis();
        if (nextWeeklyChange > currentTime) {
            return nextWeeklyChange - currentTime;
        }

        return 10;
    }

    private void scheduleWeeklyChange() {
        scheduledWeeklyTask = WorldPartition.loop()
                .scheduleAtFixedRate(
                        () -> {
                            addWeeklyPoints();
                            log.info("Olympiad System: Added weekly points to nobles");
                            resetWeeklyMatches();
                            log.info("Olympiad System: Reset weekly matches to nobles");

                            nextWeeklyChange = ClockBridge.wallMillis()
                                    + GameSettings.OLYMPIAD
                                            .get()
                                            .schedule()
                                            .week()
                                            .toMillis();
                        },
                        getMillisToWeekChange(),
                        GameSettings.OLYMPIAD.get().schedule().week().toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    protected void addWeeklyPoints() {
        if (period == 1) {
            return;
        }

        for (StatSet nobleInfo : nobleStats.values()) {
            nobleInfo.set(
                    POINTS,
                    Math.clamp(
                            nobleInfo.getInt(POINTS, 0)
                                    + GameSettings.OLYMPIAD.get().points().weekly(),
                            0,
                            (nobleInfo.getInt(COMP_DONE, 0)
                                            * GameSettings.OLYMPIAD
                                                    .get()
                                                    .points()
                                                    .maxPerMatch())
                                    + (GameSettings.OLYMPIAD.get().points().weekly() * 4)));
        }
    }

    protected void resetWeeklyMatches() {
        if (period == 1) {
            return;
        }

        for (StatSet nobleInfo : nobleStats.values()) {
            nobleInfo.set(COMP_DONE_WEEK, 0);
            nobleInfo.set(COMP_DONE_WEEK_CLASSED, 0);
            nobleInfo.set(COMP_DONE_WEEK_NON_CLASSED, 0);
            nobleInfo.set(COMP_DONE_WEEK_TEAM, 0);
        }
    }

    public List<OlympiadStatus> statusRows() {
        WorldPartition.assertOwner();
        return List.of(OlympiadStatus.builder()
                .id(0)
                .currentCycle(currentCycle)
                .period(OlympiadPeriod.values()[period])
                .olympiadEndsAt(instantOrNull(olympiadEnd))
                .validationEndsAt(instantOrNull(validationEnd))
                .nextWeeklyChangeAt(instantOrNull(nextWeeklyChange))
                .build());
    }

    public List<OlympiadNoble> nobleRows() {
        WorldPartition.assertOwner();
        final List<OlympiadNoble> rows = new ArrayList<>(nobleStats.size());
        for (Entry<Integer, StatSet> entry : nobleStats.entrySet()) {
            final StatSet nobleInfo = entry.getValue();
            IdManager.getInstance()
                    .findId(entry.getKey())
                    .ifPresent(characterId -> rows.add(OlympiadNoble.builder()
                            .characterId(characterId)
                            .classId(nobleInfo.getInt(CLASS_ID))
                            .olympiadPoints(nobleInfo.getInt(POINTS))
                            .competitionsDone(nobleInfo.getInt(COMP_DONE))
                            .competitionsWon(nobleInfo.getInt(COMP_WON))
                            .competitionsLost(nobleInfo.getInt(COMP_LOST))
                            .competitionsDrawn(nobleInfo.getInt(COMP_DRAWN))
                            .competitionsDoneWeek(nobleInfo.getInt(COMP_DONE_WEEK))
                            .competitionsDoneWeekClassed(nobleInfo.getInt(COMP_DONE_WEEK_CLASSED))
                            .competitionsDoneWeekNonClassed(nobleInfo.getInt(COMP_DONE_WEEK_NON_CLASSED))
                            .competitionsDoneWeekTeam(nobleInfo.getInt(COMP_DONE_WEEK_TEAM))
                            .build()));
        }
        return rows;
    }

    public List<OlympiadNobleSnapshot> snapshotRows() {
        WorldPartition.assertOwner();
        final List<OlympiadNobleSnapshot> rows = new ArrayList<>(snapshot.size());
        for (Entry<Integer, StatSet> entry : snapshot.entrySet()) {
            final StatSet noble = entry.getValue();
            IdManager.getInstance()
                    .findId(entry.getKey())
                    .ifPresent(characterId -> rows.add(OlympiadNobleSnapshot.builder()
                            .characterId(characterId)
                            .classId(noble.getInt(CLASS_ID))
                            .olympiadPoints(noble.getInt(POINTS))
                            .competitionsDone(noble.getInt(COMP_DONE))
                            .competitionsWon(noble.getInt(COMP_WON))
                            .competitionsLost(noble.getInt(COMP_LOST))
                            .competitionsDrawn(noble.getInt(COMP_DRAWN))
                            .build()));
        }
        return rows;
    }

    public List<OlympiadPasses> passesRows() {
        WorldPartition.assertOwner();
        final List<OlympiadPasses> rows = new ArrayList<>(unclaimedPasses.size());
        unclaimedPasses.forEach((noble, passes) -> IdManager.getInstance()
                .findId(noble)
                .ifPresent(characterId -> rows.add(OlympiadPasses.builder()
                        .characterId(characterId)
                        .passes(passes)
                        .build())));
        return rows;
    }

    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        nobleStats.remove(handle);
        snapshot.remove(handle);
        unclaimedPasses.remove(handle);
    }

    /** Fights are only added: the write runs off the loop and is tried again until it commits, keyed by the fight's id. */
    public void saveFight(OlympiadFight fight) {
        WorldPartition.assertOwner();
        queries.runUntilCommitted(
                "Olympiad fight " + fight.id(),
                () -> {
                    fightRepository.insert(fight);
                    return fight;
                },
                WorldPartition::offer,
                _ -> {});
    }

    /** The period that ends becomes the snapshot its rankings and the monthly leaderboard read. */
    protected void updateMonthlyData() {
        snapshot.clear();
        for (Entry<Integer, StatSet> entry : nobleStats.entrySet()) {
            final StatSet noble = entry.getValue();
            final StatSet copy = new StatSet();
            copy.set(CLASS_ID, noble.getInt(CLASS_ID));
            copy.set(POINTS, noble.getInt(POINTS));
            copy.set(COMP_DONE, noble.getInt(COMP_DONE));
            copy.set(COMP_WON, noble.getInt(COMP_WON));
            copy.set(COMP_LOST, noble.getInt(COMP_LOST));
            copy.set(COMP_DRAWN, noble.getInt(COMP_DRAWN));
            snapshot.put(entry.getKey(), copy);
        }
    }

    /** @return for each class the best noble with the matches it takes and a win */
    Map<Integer, Integer> findHeroCandidates() {
        final Map<Integer, Entry<Integer, StatSet>> best = new HashMap<>();
        for (Entry<Integer, StatSet> noble : nobleStats.entrySet()) {
            final StatSet stats = noble.getValue();
            if ((stats.getInt(COMP_DONE) >= GameSettings.OLYMPIAD.get().passes().minMatches())
                    && (stats.getInt(COMP_WON) > 0)) {
                best.merge(stats.getInt(CLASS_ID), noble, BinaryOperator.minBy(Entry.comparingByValue(RANKING)));
            }
        }
        final Map<Integer, Integer> candidates = new HashMap<>();
        best.forEach((classId, noble) -> candidates.put(classId, noble.getKey()));
        return candidates;
    }

    protected void sortHerosToBe() {
        if (period != 1) {
            return;
        }

        // Those of the cycle before, when the server has not been started since.
        heroesToBe.clear();
        // Thousands of lines at once fill the queue of the log, and the world would wait for it.
        MassWork.run(MassWork.Kind.CROWD, () -> OLYMPIAD_LOG.info("Noble,charid,classid,compDone,points"));
        StatSet nobleInfo;
        for (Entry<Integer, StatSet> entry : nobleStats.entrySet()) {
            nobleInfo = entry.getValue();
            if (nobleInfo == null) {
                continue;
            }

            final int charId = entry.getKey();
            final int classId = nobleInfo.getInt(CLASS_ID);
            final String charName = nobleInfo.getString(CHAR_NAME);
            final int points = nobleInfo.getInt(POINTS);
            final int compDone = nobleInfo.getInt(COMP_DONE);

            MassWork.run(
                    MassWork.Kind.CROWD,
                    () -> OLYMPIAD_LOG.info("{},{},{},{},{}", charName, charId, classId, compDone, points));
        }

        StatSet hero;
        final List<StatSet> soulHounds = new ArrayList<>();
        final Map<Integer, Integer> candidates = findHeroCandidates();
        for (int element : HERO_IDS) {
            final Integer candidate = candidates.get(element);
            if (candidate != null) {
                hero = new StatSet();
                hero.set(CLASS_ID, element);
                hero.set(CHAR_ID, candidate);
                hero.set(CHAR_NAME, CharInfoTable.getInstance().getNameById(candidate));

                final String heroName = hero.getString(CHAR_NAME);
                MassWork.run(
                        MassWork.Kind.CROWD, () -> OLYMPIAD_LOG.info("Hero {},{},{}", heroName, candidate, element));
                if ((element == 132) || (element == 133)) // Male & Female Soulhounds rank as one hero class
                {
                    hero = nobleStats.get(hero.getInt(CHAR_ID));
                    hero.set(CHAR_ID, candidate);
                    soulHounds.add(hero);
                } else {
                    heroesToBe.add(hero);
                }
            }
        }

        switch (soulHounds.size()) {
            case 0: {
                break;
            }
            case 1: {
                hero = new StatSet();
                final StatSet winner = soulHounds.get(0);
                hero.set(CLASS_ID, winner.getInt(CLASS_ID));
                hero.set(CHAR_ID, winner.getInt(CHAR_ID));
                hero.set(CHAR_NAME, winner.getString(CHAR_NAME));

                heroesToBe.add(hero);
                break;
            }
            case 2: {
                hero = new StatSet();
                StatSet winner;
                final StatSet hero1 = soulHounds.get(0);
                final StatSet hero2 = soulHounds.get(1);
                final int hero1Points = hero1.getInt(POINTS);
                final int hero2Points = hero2.getInt(POINTS);
                final int hero1Comps = hero1.getInt(COMP_DONE);
                final int hero2Comps = hero2.getInt(COMP_DONE);
                final int hero1Wins = hero1.getInt(COMP_WON);
                final int hero2Wins = hero2.getInt(COMP_WON);

                if (hero1Points > hero2Points) {
                    winner = hero1;
                } else if (hero2Points > hero1Points) {
                    winner = hero2;
                } else if (hero1Comps > hero2Comps) {
                    winner = hero1;
                } else if (hero2Comps > hero1Comps) {
                    winner = hero2;
                } else if (hero1Wins > hero2Wins) {
                    winner = hero1;
                } else {
                    winner = hero2;
                }

                hero.set(CLASS_ID, winner.getInt(CLASS_ID));
                hero.set(CHAR_ID, winner.getInt(CHAR_ID));
                hero.set(CHAR_NAME, winner.getString(CHAR_NAME));

                heroesToBe.add(hero);
                break;
            }
        }
    }

    /** The ten best nobles of the class with the matches it takes, of the last period when it is shown. */
    public List<String> getClassLeaderBoard(int classId) {
        WorldPartition.assertOwner();
        final List<Integer> classIds = classId == PlayerClass.MALE_SOUL_HOUND.getId()
                ? List.of(classId, PlayerClass.FEMALE_SOUL_HOUND.getId())
                : List.of(classId);
        final Map<Integer, StatSet> nobles = GameSettings.OLYMPIAD.get().monthlyWinnersShown() ? snapshot : nobleStats;
        return nobles.entrySet().stream()
                .filter(noble -> classIds.contains(noble.getValue().getInt(CLASS_ID)))
                .filter(noble -> noble.getValue().getInt(COMP_DONE)
                        >= GameSettings.OLYMPIAD.get().passes().minMatches())
                .sorted(Entry.comparingByValue(RANKING))
                .limit(10)
                .map(noble -> CharInfoTable.getInstance().getNameById(noble.getKey()))
                .toList();
    }

    public int getNoblePoints(int objId) {
        WorldPartition.assertOwner();
        return !nobleStats.containsKey(objId) ? 0 : nobleStats.get(objId).getInt(POINTS);
    }

    public int getLastNobleOlympiadPoints(int objId) {
        WorldPartition.assertOwner();
        final StatSet noble = snapshot.get(objId);
        return noble == null ? 0 : noble.getInt(POINTS);
    }

    public int getCompetitionDone(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_DONE) : 0;
    }

    public int getCompetitionWon(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_WON) : 0;
    }

    public int getCompetitionLost(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_LOST) : 0;
    }

    public int getCompetitionDoneWeek(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_DONE_WEEK) : 0;
    }

    public int getCompetitionDoneWeekClassed(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_DONE_WEEK_CLASSED) : 0;
    }

    public int getCompetitionDoneWeekNonClassed(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_DONE_WEEK_NON_CLASSED) : 0;
    }

    public int getCompetitionDoneWeekTeam(int objId) {
        WorldPartition.assertOwner();
        return nobleStats.containsKey(objId) ? nobleStats.get(objId).getInt(COMP_DONE_WEEK_TEAM) : 0;
    }

    public int getRemainingWeeklyMatches(int objId) {
        WorldPartition.assertOwner();
        return Math.max(GameSettings.OLYMPIAD.get().weeklyMatches().total() - getCompetitionDoneWeek(objId), 0);
    }

    public int getRemainingWeeklyMatchesClassed(int objId) {
        WorldPartition.assertOwner();
        return Math.max(
                GameSettings.OLYMPIAD.get().weeklyMatches().classed() - getCompetitionDoneWeekClassed(objId), 0);
    }

    public int getRemainingWeeklyMatchesNonClassed(int objId) {
        WorldPartition.assertOwner();
        return Math.max(
                GameSettings.OLYMPIAD.get().weeklyMatches().nonClassed() - getCompetitionDoneWeekNonClassed(objId), 0);
    }

    public int getRemainingWeeklyMatchesTeam(int objId) {
        WorldPartition.assertOwner();
        return Math.max(GameSettings.OLYMPIAD.get().weeklyMatches().teams() - getCompetitionDoneWeekTeam(objId), 0);
    }

    protected void deleteNobles() {
        nobleStats.clear();
    }

    /** @return the previous stats, or null if the noble was absent. */
    StatSet addNobleStats(int charId, StatSet data) {
        return nobleStats.put(charId, data);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static Olympiad getInstance() {
        WorldPartition.assertOwner();
        final Olympiad current = instance;
        if (current == null) {
            throw new IllegalStateException("Olympiad is used before the Spring context created it.");
        }
        return current;
    }
}
