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
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.character.CharacterRowHolder;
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
import app.l2nx.highfive.raidboss.BossFight;
import app.l2nx.highfive.repository.boss.GrandBossStateRepository;
import app.l2nx.highfive.repository.boss.GrandBossZoneCharacterRepository;
import app.l2nx.highfive.repository.boss.model.GrandBossState;
import app.l2nx.highfive.repository.boss.model.GrandBossZoneCharacter;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author DaRkRaGe, Emperorc
 */
@Slf4j
@Component
@SingleWriter
public class GrandBossManager implements CharacterRowHolder {
    private static final UUID AGGREGATE_ID = AggregateIds.named(GrandBossesAggregate.TYPE);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static GrandBossManager instance;

    private final Int2ObjectLinkedOpenHashMap<GrandBoss> bosses = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<BossFight> fights = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectLinkedOpenHashMap<StatSet> storedInfo = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2IntLinkedOpenHashMap bossStatus = new Int2IntLinkedOpenHashMap();
    private final Int2ObjectLinkedOpenHashMap<BossZone> zones = new Int2ObjectLinkedOpenHashMap<>();
    // The row of each boss that has one; a spawned boss is written with its live state instead.
    private final Int2ObjectLinkedOpenHashMap<GrandBossState> states = new Int2ObjectLinkedOpenHashMap<>();

    private final GrandBossStateRepository stateRepository;
    private final GrandBossZoneCharacterRepository zoneCharacterRepository;
    private final JdbcAggregateOperations template;

    public GrandBossManager(
            GrandBossStateRepository stateRepository,
            GrandBossZoneCharacterRepository zoneCharacterRepository,
            JdbcAggregateOperations template) {
        this.stateRepository = stateRepository;
        this.zoneCharacterRepository = zoneCharacterRepository;
        this.template = template;
        instance = this;
    }

    /**
     * Runs after the zones are loaded: it lets the stored entrants into them. The rows read are the first saved-rows
     * of the aggregate.
     */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<GrandBossState> storedStates = stateRepository.findAll();
        storedStates.forEach(state -> states.put(state.npcId(), state));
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
                log.info("Next spawn date of {} is {}.", template.getName(), new Date(info.getLong("respawn_time")));
            }
        }

        log.info("Loaded {} Instances", storedInfo.size());
        final List<GrandBossZoneCharacter> storedEntrants = zoneCharacterRepository.findAll();
        admit(storedEntrants);
        WorldPartition.writeBehind()
                .register(new GrandBossesAggregate(
                        AGGREGATE_ID,
                        List.of(
                                AggregatePart.keyed(
                                        "grand_boss_states",
                                        storedStates,
                                        this::stateRows,
                                        GrandBossState::npcId,
                                        new TemplatePartWriter<>(template),
                                        stateRepository::findAll),
                                AggregatePart.keyed(
                                        "grand_boss_zone_characters",
                                        storedEntrants,
                                        this::zoneCharacterRows,
                                        GrandBossZoneCharacter::id,
                                        new TemplatePartWriter<>(template),
                                        zoneCharacterRepository::findAll))));

        WorldPartition.loop()
                .scheduleAtFixedRate(this::keepStatuses, 5 * 60 * 1000, 5 * 60 * 1000, TimeUnit.MILLISECONDS);
    }

    private void admit(List<GrandBossZoneCharacter> entrants) {
        final Map<Integer, List<UUID>> allowedByZone = new LinkedHashMap<>();
        for (GrandBossZoneCharacter entrant : entrants) {
            allowedByZone
                    .computeIfAbsent(entrant.id().zoneId(), _ -> new ArrayList<>())
                    .add(entrant.id().characterId());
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

    public List<GrandBossState> stateRows() {
        WorldPartition.assertOwner();
        final List<GrandBossState> rows = new ArrayList<>(states.size());
        for (Int2ObjectMap.Entry<GrandBossState> entry : states.int2ObjectEntrySet()) {
            final GrandBoss boss = bosses.get(entry.getIntKey());
            final StatSet info = storedInfo.get(entry.getIntKey());
            rows.add((boss == null) || (info == null) ? entry.getValue() : liveState(entry.getIntKey(), boss, info));
        }
        return rows;
    }

    /** A dead boss is written at full HP/MP: it spawns again so. */
    private GrandBossState liveState(int bossId, GrandBoss boss, StatSet info) {
        return GrandBossState.builder()
                .npcId(bossId)
                .status(bossStatus.get(bossId))
                .respawnAt(instantOrNull(info.getLong("respawn_time")))
                .currentHp(boss.isDead() ? boss.getMaxHp() : boss.getCurrentHp())
                .currentMp(boss.isDead() ? boss.getMaxMp() : boss.getCurrentMp())
                .x(boss.getX())
                .y(boss.getY())
                .z(boss.getZ())
                .heading(boss.getHeading())
                .build();
    }

    public List<GrandBossZoneCharacter> zoneCharacterRows() {
        WorldPartition.assertOwner();
        final List<GrandBossZoneCharacter> rows = new ArrayList<>();
        for (Int2ObjectMap.Entry<BossZone> zone : zones.int2ObjectEntrySet()) {
            for (UUID characterId : zone.getValue().getAllowedPlayers()) {
                rows.add(new GrandBossZoneCharacter(new GrandBossZoneCharacter.Key(characterId, zone.getIntKey())));
            }
        }
        return rows;
    }

    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        for (BossZone zone : zones.values()) {
            final List<UUID> allowed = zone.getAllowedPlayers();
            if (allowed.contains(characterId)) {
                zone.setAllowedPlayers(allowed.stream()
                        .filter(entrant -> !entrant.equals(characterId))
                        .toList());
            }
        }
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
        info.set("respawn_time", state == null ? 0 : epochMillisOrZero(state.respawnAt()));
        final boolean hpMpStored = (state != null) && (state.currentHp() != null);
        info.set("currentHP", hpMpStored ? state.currentHp() : template.getBaseHpMax());
        info.set("currentMP", hpMpStored ? state.currentMp() : template.getBaseMpMax());
        return info;
    }

    public void addZone(BossZone zone) {
        WorldPartition.assertOwner();
        zones.put(zone.getId(), zone);
    }

    public List<BossZone> getZones() {
        WorldPartition.assertOwner();
        return List.copyOf(zones.values());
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
        keepStatus(bossId);
    }

    /**
     * The status and the date in one step: a dead boss without a date stands there again after a restart. For the handler of the
     * death itself, not of a kill, of which a script hears only from a player. It is stored at once and not
     * with the window of the write-behind, to which only a failed save is left.
     */
    public void recordDeath(int bossId, int deadStatus, Instant comesBack) {
        WorldPartition.assertOwner();
        storedInfo.get(bossId).set("respawn_time", comesBack.toEpochMilli());
        setStatus(bossId, deadStatus);
        log.info("Boss {} comes back at {}", bossId, comesBack);
        WorldPartition.writeBehind().save(AGGREGATE_ID, CommitMode.SYNCHRONOUS, _ -> {});
    }

    public void addBoss(GrandBoss boss) {
        WorldPartition.assertOwner();
        if (boss != null) {
            bosses.put(boss.getId(), boss);
        }
    }

    public void addFight(int bossId, BossFight fight) {
        WorldPartition.assertOwner();
        fights.put(bossId, fight);
    }

    /** @return {@code null} for a boss whose script is of the old kind, or has no fight to operate */
    public BossFight getFight(int bossId) {
        WorldPartition.assertOwner();
        return fights.get(bossId);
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
        keepStatus(bossId);
    }

    // A boss whose status never changed gets its row here.
    private void keepStatuses() {
        for (IntIterator bossIds = storedInfo.keySet().iterator(); bossIds.hasNext(); ) {
            keepStatus(bossIds.nextInt());
        }
    }

    private void keepStatus(int bossId) {
        final int status = bossStatus.get(bossId);
        final GrandBossState row = states.get(bossId);
        states.put(
                bossId,
                (row == null ? GrandBossState.builder().npcId(bossId) : row.toBuilder())
                        .status(status)
                        .respawnAt(instantOrNull(storedInfo.get(bossId).getLong("respawn_time")))
                        .build());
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
