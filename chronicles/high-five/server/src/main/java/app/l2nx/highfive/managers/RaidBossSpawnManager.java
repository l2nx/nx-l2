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
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * @author godson
 */
@Slf4j
@Component
@SingleWriter
public class RaidBossSpawnManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static RaidBossSpawnManager instance;

    private final Int2ObjectLinkedOpenHashMap<RaidBoss> bosses = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<Spawn> spawns = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<StatSet> storedInfo = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<ScheduledFuture<?>> schedules = new Int2ObjectLinkedOpenHashMap<>();

    private final RaidBossStateRepository stateRepository;

    public RaidBossSpawnManager(RaidBossStateRepository stateRepository) {
        this.stateRepository = stateRepository;
        instance = this;
    }

    /**
     * Spawns the datapack raid bosses with their stored state; a boss without a stored state was never killed and
     * spawns now at full HP/MP.
     */
    public void load() {
        WorldPartition.assertOwner();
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

        final Map<Integer, RaidBossState> states;
        try {
            states = stateRepository.findAll().stream()
                    .collect(Collectors.toMap(RaidBossState::npcId, Function.identity()));
        } catch (DataAccessException e) {
            log.warn("Could not load raid boss states: {}", e.getMessage(), e);
            return;
        }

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
                    addNewSpawn(spawnDat, epochMillisOrZero(state.respawnTime()), state.currentHp(), state.currentMp());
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
                updateDb();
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

    /**
     * Saves the state of the datapack bosses only: a boss an admin spawned by hand is not kept over a restart.
     */
    private void updateDb() {
        final List<RaidBossState> states = new ArrayList<>();
        for (Int2ObjectMap.Entry<StatSet> entry : storedInfo.int2ObjectEntrySet()) {
            final int bossId = entry.getIntKey();
            if (RaidBossSpawnData.getInstance().getSpawn(bossId) == null) {
                continue;
            }

            final RaidBoss boss = bosses.get(bossId);
            if (boss == null) {
                continue;
            }

            final StatSet info = entry.getValue();
            if (boss.getRaidStatus() == RaidBossStatus.ALIVE) {
                storeAlive(boss, info);
            }

            states.add(RaidBossState.builder()
                    .npcId(bossId)
                    .respawnTime(instantOrNull(info.getLong("respawnTime")))
                    .currentHp(boss.isDead() ? boss.getMaxHp() : info.getDouble("currentHP"))
                    .currentMp(boss.isDead() ? boss.getMaxMp() : info.getDouble("currentMP"))
                    .build());
        }

        try {
            stateRepository.saveAll(states);
        } catch (DataAccessException e) {
            log.warn("Could not save raid boss states: {}", e.getMessage(), e);
        }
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

    public void cleanUp() {
        WorldPartition.assertOwner();
        updateDb();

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
