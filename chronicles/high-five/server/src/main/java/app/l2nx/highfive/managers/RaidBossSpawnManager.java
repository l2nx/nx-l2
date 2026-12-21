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
package app.l2nx.highfive.managers;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.NpcConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.holders.RaidBossSpawn;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.RaidBossSpawnData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.boss.RaidBossStateRepository;
import app.l2nx.highfive.repository.boss.model.RaidBossState;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author godson
 */
@Slf4j
@Component
@SingleWriter
public class RaidBossSpawnManager {
    private static final UUID AGGREGATE_ID = AggregateIds.named(RaidBossesAggregate.TYPE);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static RaidBossSpawnManager instance;

    private final Int2ObjectLinkedOpenHashMap<RaidBoss> bosses = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<Spawn> spawns = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<StatSet> storedInfo = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<ScheduledFuture<?>> schedules = new Int2ObjectLinkedOpenHashMap<>();
    // The state of every boss with a row; a spawned datapack boss is written with its live state instead.
    private final Int2ObjectLinkedOpenHashMap<RaidBossState> states = new Int2ObjectLinkedOpenHashMap<>();

    private final RaidBossStateRepository stateRepository;
    private final JdbcAggregateOperations template;

    public RaidBossSpawnManager(RaidBossStateRepository stateRepository, JdbcAggregateOperations template) {
        this.stateRepository = stateRepository;
        this.template = template;
        instance = this;
    }

    /** Reads the states once and spawns the bosses; the rows read are the first saved-rows of the aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<RaidBossState> stored = stateRepository.findAll();
        stored.forEach(state -> states.put(state.npcId(), state));
        WorldPartition.writeBehind()
                .register(new RaidBossesAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "raid_boss_states",
                                stored,
                                this::stateRows,
                                RaidBossState::npcId,
                                new TemplatePartWriter<>(template),
                                stateRepository::findAll))));
        respawn();
    }

    /**
     * Spawns the datapack raid bosses again with the states memory holds: the rows lag them until the next save. A
     * boss without a state was never killed and spawns now at full HP/MP.
     */
    public void respawn() {
        WorldPartition.assertOwner();
        captureLiveStates();
        // A deletion takes the spawn out of the map the walk would otherwise iterate.
        try (ScratchBuffers.Snapshot<Spawn> previous = ScratchBuffers.snapshot(spawns.values())) {
            for (Spawn spawn : previous) {
                deleteSpawn(spawn);
            }
        }

        bosses.clear();
        spawns.clear();
        storedInfo.clear();
        schedules.clear();

        for (RaidBossSpawn boss : RaidBossSpawnData.getInstance().getSpawns()) {
            try {
                final NpcTemplate template = NpcData.getInstance().getTemplate(boss.npcId());
                final Spawn spawnDat = new Spawn(template);
                spawnDat.setXYZ(
                        boss.spawnPoint().x(),
                        boss.spawnPoint().y(),
                        boss.spawnPoint().z());
                spawnDat.setAmount(1);
                spawnDat.setHeading(boss.spawnPoint().heading());
                spawnDat.setRespawnDelay(boss.respawnDelay(), boss.respawnRandom());
                final RaidBossState state = states.get(boss.npcId());
                if (state == null) {
                    addNewSpawn(spawnDat, 0, template.getBaseHpMax(), template.getBaseMpMax());
                } else {
                    addNewSpawn(spawnDat, epochMillisOrZero(state.respawnAt()), state.currentHp(), state.currentMp());
                }
            } catch (Exception e) {
                log.warn("Could not spawn raid boss {}: {}", boss.npcId(), e.getMessage(), e);
            }
        }

        log.info("Loaded {} Instances", bosses.size());
        log.info("Scheduled {} Instances", schedules.size());
    }

    private void spawnScheduled(int bossId) {
        final RaidBoss raidboss = (RaidBoss) spawns.get(bossId).doSpawn();
        if (raidboss != null) {
            raidboss.setRaidStatus(RaidBossStatus.ALIVE);

            final StatSet info = new StatSet();
            info.set("currentHP", raidboss.getCurrentHp());
            info.set("currentMP", raidboss.getCurrentMp());
            info.set("respawnTime", 0);
            storedInfo.put(bossId, info);

            log.info("Spawning Raid Boss {}", raidboss.getName());
            bosses.put(bossId, raidboss);
        }

        schedules.remove(bossId);
    }

    public void updateStatus(RaidBoss boss, boolean isBossDead) {
        WorldPartition.assertOwner();
        final StatSet info = storedInfo.get(boss.getId());
        if (info == null) {
            return;
        }

        if (isBossDead) {
            boss.setRaidStatus(RaidBossStatus.DEAD);

            final int respawnMinDelay =
                    (int) (boss.getSpawn().getRespawnMinDelay() * NpcConfig.RAID_MIN_RESPAWN_MULTIPLIER);
            final int respawnMaxDelay =
                    (int) (boss.getSpawn().getRespawnMaxDelay() * NpcConfig.RAID_MAX_RESPAWN_MULTIPLIER);
            final int respawnDelay = respawnMinDelay < respawnMaxDelay
                    ? ClockBridge.random().nextInt(respawnMinDelay, respawnMaxDelay + 1)
                    : respawnMinDelay;
            final long respawnTime = ClockBridge.wallMillis() + respawnDelay;
            info.set("currentHP", boss.getMaxHp());
            info.set("currentMP", boss.getMaxMp());
            info.set("respawnTime", respawnTime);
            if (!schedules.containsKey(boss.getId()) && ((respawnMinDelay > 0) || (respawnMaxDelay > 0))) {
                final Calendar time = ClockBridge.calendar();
                time.setTimeInMillis(respawnTime);
                log.info("Updated {} respawn time to {}", boss.getName(), time.getTime());
                schedule(boss.getId(), respawnDelay);
            }
        } else {
            storeAlive(boss, info);
        }
    }

    private void storeAlive(RaidBoss boss, StatSet info) {
        boss.setRaidStatus(RaidBossStatus.ALIVE);
        info.set("currentHP", boss.getCurrentHp());
        info.set("currentMP", boss.getCurrentMp());
        info.set("respawnTime", 0);
    }

    private void schedule(int bossId, long delay) {
        schedules.put(
                bossId, WorldPartition.loop().schedule(() -> spawnScheduled(bossId), delay, TimeUnit.MILLISECONDS));
    }

    public void addNewSpawn(Spawn spawnDat, long respawnTime, double currentHP, double currentMP) {
        WorldPartition.assertOwner();
        if ((spawnDat == null) || spawns.containsKey(spawnDat.getId())) {
            return;
        }

        final int bossId = spawnDat.getId();
        final long currentTime = ClockBridge.wallMillis();
        SpawnTable.getInstance().addSpawn(spawnDat);
        if ((respawnTime == 0) || (currentTime > respawnTime)) {
            final RaidBoss raidboss = (RaidBoss) spawnDat.doSpawn();
            if (raidboss != null) {
                raidboss.setCurrentHp(currentHP);
                raidboss.setCurrentMp(currentMP);
                raidboss.setRaidStatus(RaidBossStatus.ALIVE);

                bosses.put(bossId, raidboss);

                final StatSet info = new StatSet();
                info.set("currentHP", currentHP);
                info.set("currentMP", currentMP);
                info.set("respawnTime", 0);
                storedInfo.put(bossId, info);
            }
        } else {
            schedule(bossId, respawnTime - currentTime);
        }

        spawns.put(bossId, spawnDat);
    }

    private void deleteSpawn(Spawn spawnDat) {
        final int bossId = spawnDat.getId();
        if (!spawns.containsKey(bossId)) {
            return;
        }

        SpawnTable.getInstance().removeSpawn(spawnDat);
        spawns.remove(bossId);
        bosses.remove(bossId);
        final ScheduledFuture<?> schedule = schedules.remove(bossId);
        if (schedule != null) {
            schedule.cancel(true);
        }

        storedInfo.remove(bossId);
    }

    /** Only the datapack bosses are kept over a restart, not one an admin spawned by hand. */
    public List<RaidBossState> stateRows() {
        WorldPartition.assertOwner();
        final Int2ObjectLinkedOpenHashMap<RaidBossState> rows = new Int2ObjectLinkedOpenHashMap<>(states);
        for (Int2ObjectMap.Entry<RaidBoss> entry : bosses.int2ObjectEntrySet()) {
            if (RaidBossSpawnData.getInstance().getSpawn(entry.getIntKey()) != null) {
                rows.put(entry.getIntKey(), liveState(entry.getIntKey(), entry.getValue()));
            }
        }
        return List.copyOf(rows.values());
    }

    /** A dead boss is written at full HP/MP: it spawns again so. */
    private RaidBossState liveState(int bossId, RaidBoss boss) {
        final StatSet info = storedInfo.get(bossId);
        final boolean alive = boss.getRaidStatus() == RaidBossStatus.ALIVE;
        final double hp;
        final double mp;
        if (boss.isDead()) {
            hp = boss.getMaxHp();
            mp = boss.getMaxMp();
        } else if (alive) {
            hp = boss.getCurrentHp();
            mp = boss.getCurrentMp();
        } else {
            hp = info.getDouble("currentHP");
            mp = info.getDouble("currentMP");
        }
        return RaidBossState.builder()
                .npcId(bossId)
                .respawnAt(alive ? null : instantOrNull(info.getLong("respawnTime")))
                .currentHp(hp)
                .currentMp(mp)
                .build();
    }

    private void captureLiveStates() {
        stateRows().forEach(state -> states.put(state.npcId(), state));
    }

    public String[] getAllRaidBossStatus() {
        WorldPartition.assertOwner();
        final String[] msg = new String[bosses.size()];
        int index = 0;
        for (RaidBoss boss : bosses.values()) {
            msg[index++] = boss.getName() + ": " + boss.getRaidStatus().name();
        }

        return msg;
    }

    public String getRaidBossStatus(int bossId) {
        WorldPartition.assertOwner();
        String msg = "RaidBoss Status..." + System.lineSeparator();
        final RaidBoss boss = bosses.get(bossId);
        if (boss != null) {
            msg += boss.getName() + ": " + boss.getRaidStatus().name();
        }

        return msg;
    }

    public RaidBossStatus getRaidBossStatusId(int bossId) {
        WorldPartition.assertOwner();
        final RaidBoss boss = bosses.get(bossId);
        if (boss != null) {
            return boss.getRaidStatus();
        } else if (schedules.containsKey(bossId)) {
            return RaidBossStatus.DEAD;
        } else {
            return RaidBossStatus.UNDEFINED;
        }
    }

    public void notifySpawnNightBoss(RaidBoss raidboss) {
        WorldPartition.assertOwner();
        final StatSet info = new StatSet();
        info.set("currentHP", raidboss.getCurrentHp());
        info.set("currentMP", raidboss.getCurrentMp());
        info.set("respawnTime", 0);
        raidboss.setRaidStatus(RaidBossStatus.ALIVE);

        storedInfo.put(raidboss.getId(), info);

        log.info("Spawning Night Raid Boss {}", raidboss.getName());
        bosses.put(raidboss.getId(), raidboss);
    }

    public boolean isDefined(int bossId) {
        WorldPartition.assertOwner();
        return spawns.containsKey(bossId);
    }

    /** @return the spawned boss, {@code null} when it is not alive in the world */
    public RaidBoss getBoss(int bossId) {
        WorldPartition.assertOwner();
        return bosses.get(bossId);
    }

    /** The states stay in memory for the save and a later {@link #respawn}. */
    public void cleanUp() {
        WorldPartition.assertOwner();
        captureLiveStates();

        bosses.clear();

        for (ScheduledFuture<?> schedule : schedules.values()) {
            schedule.cancel(true);
        }

        schedules.clear();

        storedInfo.clear();
        spawns.clear();
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static RaidBossSpawnManager getInstance() {
        WorldPartition.assertOwner();
        final RaidBossSpawnManager current = instance;
        if (current == null) {
            throw new IllegalStateException("RaidBossSpawnManager is used before the Spring context created it.");
        }
        return current;
    }
}
