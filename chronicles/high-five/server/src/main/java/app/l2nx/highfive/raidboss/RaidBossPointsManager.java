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
package app.l2nx.highfive.raidboss;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.identity.CharacterRowHolder;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.raidboss.repository.CharacterRaidPoint;
import app.l2nx.highfive.raidboss.repository.CharacterRaidPointRepository;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author Kerberos, JIV
 */
@Slf4j
@Component
@SingleWriter
public class RaidBossPointsManager implements CharacterRowHolder {
    private static final UUID AGGREGATE_ID = AggregateIds.named(RaidPointsAggregate.TYPE);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static RaidBossPointsManager instance;

    private final Int2ObjectLinkedOpenHashMap<Int2IntLinkedOpenHashMap> list = new Int2ObjectLinkedOpenHashMap<>();

    private final CharacterRaidPointRepository raidPointRepository;
    private final JdbcAggregateOperations template;

    public RaidBossPointsManager(CharacterRaidPointRepository raidPointRepository, JdbcAggregateOperations template) {
        this.raidPointRepository = raidPointRepository;
        this.template = template;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        init();

        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        final ZonedDateTime todayResetTime = now.with(LocalTime.of(0, 10));
        final ZonedDateTime nextResetTime = todayResetTime.isBefore(now) ? todayResetTime.plusDays(1) : todayResetTime;
        WorldPartition.loop()
                .scheduleAtFixedRate(
                        this::resetRaidPoints,
                        nextResetTime.toInstant().toEpochMilli() - ClockBridge.wallMillis(),
                        86400000,
                        TimeUnit.MILLISECONDS);
    }

    /** Reads the points once; the rows read are the first saved-rows of the aggregate. */
    @StartupPass
    private void init() {
        final List<CharacterRaidPoint> stored = raidPointRepository.findAll();
        for (CharacterRaidPoint row : stored) {
            list.computeIfAbsent(
                            IdManager.getInstance().handleOf(row.id().characterId()),
                            _ -> new Int2IntLinkedOpenHashMap())
                    .put(row.id().npcId(), row.points());
        }
        WorldPartition.writeBehind()
                .register(new RaidPointsAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "character_raid_points",
                                stored,
                                this::pointRows,
                                CharacterRaidPoint::id,
                                new TemplatePartWriter<>(template),
                                raidPointRepository::findAll))));
        log.info("Loaded {} Characters Raid Points.", list.size());
    }

    public List<CharacterRaidPoint> pointRows() {
        WorldPartition.assertOwner();
        final List<CharacterRaidPoint> rows = new ArrayList<>();
        for (Int2ObjectMap.Entry<Int2IntLinkedOpenHashMap> owner : list.int2ObjectEntrySet()) {
            final Optional<UUID> characterId = IdManager.getInstance().findId(owner.getIntKey());
            if (characterId.isEmpty()) {
                continue;
            }
            for (Int2IntMap.Entry boss : owner.getValue().int2IntEntrySet()) {
                rows.add(new CharacterRaidPoint(
                        new CharacterRaidPoint.Key(characterId.get(), boss.getIntKey()), boss.getIntValue()));
            }
        }
        return rows;
    }

    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        list.remove(handle);
    }

    private void resetRaidPoints() {
        final Calendar calendar = ClockBridge.calendar();
        if (calendar.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
            return;
        }

        // The reputation the ranks give and the points they are taken from commit together.
        WorldPartition.writeBehind().move(this::rewardRanksAndReset);
        log.info("Reset task launched.");
    }

    private void rewardRanksAndReset() {
        final Map<Integer, Integer> rankList =
                RaidBossPointsManager.getInstance().getRankList();
        for (Clan clan : ClanTable.getInstance().getClans()) {
            for (Entry<Integer, Integer> entry : rankList.entrySet()) {
                if ((entry.getValue() <= 100) && clan.isMember(entry.getKey())) {
                    int reputation = 0;
                    switch (entry.getValue()) {
                        case 1: {
                            reputation = FeatureConfig.RAID_RANKING_1ST;
                            break;
                        }
                        case 2: {
                            reputation = FeatureConfig.RAID_RANKING_2ND;
                            break;
                        }
                        case 3: {
                            reputation = FeatureConfig.RAID_RANKING_3RD;
                            break;
                        }
                        case 4: {
                            reputation = FeatureConfig.RAID_RANKING_4TH;
                            break;
                        }
                        case 5: {
                            reputation = FeatureConfig.RAID_RANKING_5TH;
                            break;
                        }
                        case 6: {
                            reputation = FeatureConfig.RAID_RANKING_6TH;
                            break;
                        }
                        case 7: {
                            reputation = FeatureConfig.RAID_RANKING_7TH;
                            break;
                        }
                        case 8: {
                            reputation = FeatureConfig.RAID_RANKING_8TH;
                            break;
                        }
                        case 9: {
                            reputation = FeatureConfig.RAID_RANKING_9TH;
                            break;
                        }
                        case 10: {
                            reputation = FeatureConfig.RAID_RANKING_10TH;
                            break;
                        }
                        default: {
                            if (entry.getValue() <= 50) {
                                reputation = FeatureConfig.RAID_RANKING_UP_TO_50TH;
                            } else {
                                reputation = FeatureConfig.RAID_RANKING_UP_TO_100TH;
                            }
                            break;
                        }
                    }

                    clan.addReputationScore(reputation);
                }
            }
        }

        cleanUp();
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    public void addPoints(Player player, int bossId, int points) {
        WorldPartition.assertOwner();
        list.computeIfAbsent(player.getObjectId(), _ -> new Int2IntLinkedOpenHashMap())
                .addTo(bossId, points);
    }

    public int getPointsByOwnerId(int ownerId) {
        WorldPartition.assertOwner();
        final Int2IntLinkedOpenHashMap tmpPoint = list.get(ownerId);
        if (tmpPoint == null) {
            return 0;
        }

        int totalPoints = 0;
        for (int points : tmpPoint.values()) {
            totalPoints += points;
        }

        return totalPoints;
    }

    /**
     * @return a read-only copy of the points by raid boss id, {@code null} when the player has none; a packet encodes
     *     it off the loop
     */
    public Map<Integer, Integer> getList(Player player) {
        WorldPartition.assertOwner();
        final Int2IntLinkedOpenHashMap points = list.get(player.getObjectId());
        return points == null ? null : Int2IntMaps.unmodifiable(new Int2IntLinkedOpenHashMap(points));
    }

    public void cleanUp() {
        WorldPartition.assertOwner();
        list.clear();
    }

    public int calculateRanking(int playerObjId) {
        WorldPartition.assertOwner();
        return getRankList().getOrDefault(playerObjId, 0);
    }

    public Map<Integer, Integer> getRankList() {
        WorldPartition.assertOwner();
        final Map<Integer, Integer> tmpPoints = new LinkedHashMap<>();
        for (Int2ObjectMap.Entry<Int2IntLinkedOpenHashMap> entry : this.list.int2ObjectEntrySet()) {
            final int totalPoints = getPointsByOwnerId(entry.getIntKey());
            if (totalPoints != 0) {
                tmpPoints.put(entry.getIntKey(), totalPoints);
            }
        }

        final List<Entry<Integer, Integer>> list = new ArrayList<>(tmpPoints.entrySet());
        list.sort(Comparator.comparingInt(Entry<Integer, Integer>::getValue).reversed());
        int ranking = 1;
        final Map<Integer, Integer> tmpRanking = new LinkedHashMap<>();
        for (Entry<Integer, Integer> entry : list) {
            tmpRanking.put(entry.getKey(), ranking++);
        }

        return tmpRanking;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static RaidBossPointsManager getInstance() {
        WorldPartition.assertOwner();
        final RaidBossPointsManager current = instance;
        if (current == null) {
            throw new IllegalStateException("RaidBossPointsManager is used before the Spring context created it.");
        }
        return current;
    }
}
