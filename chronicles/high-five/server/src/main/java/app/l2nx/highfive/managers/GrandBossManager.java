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
import app.l2nx.highfive.data.holders.GrandBossSpawn;
import app.l2nx.highfive.data.holders.SpawnPoint;
import app.l2nx.highfive.data.xml.GrandBossData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.boss.GrandBossStateRepository;
import app.l2nx.highfive.repository.boss.GrandBossZoneCharacterRepository;
import app.l2nx.highfive.repository.boss.model.GrandBossState;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/**
 * @author DaRkRaGe, Emperorc
 */
@Slf4j
@Component
@SingleWriter
public class GrandBossManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static GrandBossManager instance;

    private final Int2ObjectLinkedOpenHashMap<GrandBoss> bosses = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<StatSet> storedInfo = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2IntLinkedOpenHashMap bossStatus = new Int2IntLinkedOpenHashMap();
    private final Int2ObjectLinkedOpenHashMap<BossZone> zones = new Int2ObjectLinkedOpenHashMap<>();

    private final GrandBossStateRepository stateRepository;
    private final GrandBossZoneCharacterRepository zoneCharacterRepository;

    public GrandBossManager(
            GrandBossStateRepository stateRepository, GrandBossZoneCharacterRepository zoneCharacterRepository) {
        this.stateRepository = stateRepository;
        this.zoneCharacterRepository = zoneCharacterRepository;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        try {
            final Map<Integer, GrandBossState> states = stateRepository.findAll().stream()
                    .collect(Collectors.toMap(GrandBossState::npcId, Function.identity()));
            for (GrandBossSpawn boss : GrandBossData.getInstance().getBosses()) {
                final int bossId = boss.npcId();
                final NpcTemplate template = NpcData.getInstance().getTemplate(bossId);
                final GrandBossState state = states.get(bossId);
                final int status = state == null ? 0 : state.status();
                final StatSet info = toStatSet(boss, template, state);
                bossStatus.put(bossId, status);
                storedInfo.put(bossId, info);
                log.info("{}({}) status is {}.", template.getName(), bossId, status);
                if (status > 0) {
                    log.info(
                            "Next spawn date of {} is {}.", template.getName(), new Date(info.getLong("respawn_time")));
                }
            }

            log.info("Loaded {} Instances", storedInfo.size());
        } catch (DataAccessException e) {
            log.warn("Could not load grand boss states: {}", e.getMessage(), e);
        }

        WorldPartition.loop().scheduleAtFixedRate(this::storeMe, 5 * 60 * 1000, 5 * 60 * 1000, TimeUnit.MILLISECONDS);
    }

    /**
     * A boss without a row was never saved: it stands at its datapack point (none when its script places it) with
     * its template HP/MP. A row without HP/MP or position was saved by status only.
     */
    private static StatSet toStatSet(GrandBossSpawn boss, NpcTemplate template, GrandBossState state) {
        final StatSet info = new StatSet();
        final SpawnPoint datapackPoint =
                boss.spawnPoint() == null ? SpawnPoint.builder().build() : boss.spawnPoint();
        final boolean positionStored = (state != null) && (state.x() != null);
        info.set("loc_x", positionStored ? state.x() : datapackPoint.x());
        info.set("loc_y", positionStored ? state.y() : datapackPoint.y());
        info.set("loc_z", positionStored ? state.z() : datapackPoint.z());
        info.set("heading", positionStored ? state.heading() : datapackPoint.heading());
        info.set("respawn_time", state == null ? 0 : epochMillisOrZero(state.respawnTime()));
        final boolean hpMpStored = (state != null) && (state.currentHp() != null);
        info.set("currentHP", hpMpStored ? state.currentHp() : template.getBaseHpMax());
        info.set("currentMP", hpMpStored ? state.currentMp() : template.getBaseMpMax());
        return info;
    }

    public void initZones() {
        WorldPartition.assertOwner();
        final Map<Integer, List<Integer>> allowedByZone;
        try {
            allowedByZone = zoneCharacterRepository.findAll();
        } catch (DataAccessException e) {
            log.warn("Could not load grand boss zone entrants: {}", e.getMessage(), e);
            return;
        }

        allowedByZone.keySet().stream()
                .filter(zoneId -> !zones.containsKey(zoneId))
                .forEach(zoneId ->
                        log.warn("Grand boss zone {} is not in the datapack, its entrants are dropped.", zoneId));
        for (Int2ObjectMap.Entry<BossZone> e : zones.int2ObjectEntrySet()) {
            e.getValue().setAllowedPlayers(allowedByZone.getOrDefault(e.getIntKey(), new ArrayList<>()));
        }

        log.info("Initialized {} Grand Boss Zones", zones.size());
    }

    public void addZone(BossZone zone) {
        WorldPartition.assertOwner();
        zones.put(zone.getId(), zone);
    }

    public List<BossZone> getZones() {
        WorldPartition.assertOwner();
        return List.copyOf(zones.values());
    }

    public void clearZones() {
        WorldPartition.assertOwner();
        zones.clear();
    }

    public BossZone getZone(int zoneId) {
        WorldPartition.assertOwner();
        return zones.get(zoneId);
    }

    public BossZone getZone(Creature creature) {
        WorldPartition.assertOwner();
        for (BossZone zone : zones.values()) {
            if (zone.isCharacterInZone(creature)) {
                return zone;
            }
        }

        return null;
    }

    public BossZone getZone(Location loc) {
        WorldPartition.assertOwner();
        return getZone(loc.getX(), loc.getY(), loc.getZ());
    }

    public BossZone getZone(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (BossZone zone : zones.values()) {
            if (zone.isInsideZone(x, y, z)) {
                return zone;
            }
        }

        return null;
    }

    public boolean checkIfInZone(String zoneType, WorldObject obj) {
        WorldPartition.assertOwner();
        final BossZone temp = getZone(obj.getX(), obj.getY(), obj.getZ());
        return (temp != null) && temp.getName().equalsIgnoreCase(zoneType);
    }

    public boolean checkIfInZone(Player player) {
        WorldPartition.assertOwner();
        return (player != null) && (getZone(player.getX(), player.getY(), player.getZ()) != null);
    }

    public int getStatus(int bossId) {
        WorldPartition.assertOwner();
        if (!bossStatus.containsKey(bossId)) {
            throw new IllegalArgumentException("Grand boss " + bossId + " is not in GrandBosses.xml");
        }

        return bossStatus.get(bossId);
    }

    public void setStatus(int bossId, int status) {
        WorldPartition.assertOwner();
        bossStatus.put(bossId, status);
        log.info(
                "Updated {}({}) status to {}",
                NpcData.getInstance().getTemplate(bossId).getName(),
                bossId,
                status);
        updateDb(bossId, true);
    }

    public void addBoss(GrandBoss boss) {
        WorldPartition.assertOwner();
        if (boss != null) {
            bosses.put(boss.getId(), boss);
        }
    }

    public GrandBoss getBoss(int bossId) {
        WorldPartition.assertOwner();
        return bosses.get(bossId);
    }

    public StatSet getStatSet(int bossId) {
        WorldPartition.assertOwner();
        return storedInfo.get(bossId);
    }

    public void setStatSet(int bossId, StatSet info) {
        WorldPartition.assertOwner();
        storedInfo.put(bossId, info);
        updateDb(bossId, false);
    }

    public boolean storeMe() {
        WorldPartition.assertOwner();
        try {
            final Map<Integer, List<Integer>> allowedByZone = new LinkedHashMap<>();
            for (Int2ObjectMap.Entry<BossZone> e : zones.int2ObjectEntrySet()) {
                final List<Integer> list = e.getValue().getAllowedPlayers();
                if (!list.isEmpty()) {
                    allowedByZone.put(e.getIntKey(), list);
                }
            }

            zoneCharacterRepository.replaceAll(allowedByZone);
            for (IntIterator bossIds = storedInfo.keySet().iterator(); bossIds.hasNext(); ) {
                saveState(bossIds.nextInt(), false);
            }
        } catch (DataAccessException e) {
            log.warn("Couldn't store grandbosses to database:{}", e.getMessage(), e);
            return false;
        }

        return true;
    }

    public void updateDb(int bossId, boolean statusOnly) {
        WorldPartition.assertOwner();
        try {
            saveState(bossId, statusOnly);
        } catch (DataAccessException e) {
            log.warn("Couldn't update grandbosses to database:{}", e.getMessage(), e);
        }
    }

    private void saveState(int bossId, boolean statusOnly) {
        final GrandBoss boss = bosses.get(bossId);
        final StatSet info = storedInfo.get(bossId);
        if (statusOnly || (boss == null) || (info == null)) {
            stateRepository.saveStatus(bossId, bossStatus.get(bossId));
            return;
        }

        double hp = boss.getCurrentHp();
        double mp = boss.getCurrentMp();
        if (boss.isDead()) {
            hp = boss.getMaxHp();
            mp = boss.getMaxMp();
        }

        // The next spawn of the boss, a reloaded script's included, reads the stat set, not the row.
        info.set("currentHP", hp);
        info.set("currentMP", mp);
        info.set("loc_x", boss.getX());
        info.set("loc_y", boss.getY());
        info.set("loc_z", boss.getZ());
        info.set("heading", boss.getHeading());
        stateRepository.save(GrandBossState.builder()
                .npcId(bossId)
                .status(bossStatus.get(bossId))
                .respawnTime(instantOrNull(info.getLong("respawn_time")))
                .currentHp(hp)
                .currentMp(mp)
                .x(boss.getX())
                .y(boss.getY())
                .z(boss.getZ())
                .heading(boss.getHeading())
                .build());
    }

    public void cleanUp() {
        WorldPartition.assertOwner();
        storeMe();

        bosses.clear();
        storedInfo.clear();
        bossStatus.clear();
        zones.clear();
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static GrandBossManager getInstance() {
        WorldPartition.assertOwner();
        final GrandBossManager current = instance;
        if (current == null) {
            throw new IllegalStateException("GrandBossManager is used before the Spring context created it.");
        }
        return current;
    }
}
