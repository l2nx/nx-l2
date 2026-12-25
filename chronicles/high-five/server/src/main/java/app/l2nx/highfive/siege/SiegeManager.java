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
package app.l2nx.highfive.siege;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.config.ConfigReader;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.InterruptedSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.mechanics.siege.TowerSpawn;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.repository.siege.CastleSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.CastleSiegeRepository;
import app.l2nx.highfive.repository.siege.CastleSiegeRuinRepository;
import app.l2nx.highfive.repository.siege.model.CastleSiege;
import app.l2nx.highfive.repository.siege.model.CastleSiegeHeadquarters;
import app.l2nx.highfive.repository.siege.model.CastleSiegeRuin;
import app.l2nx.highfive.siege.repository.CastleSiegeClan;
import app.l2nx.highfive.siege.repository.CastleSiegeClanRepository;
import app.l2nx.highfive.siege.repository.CastleTrapUpgrade;
import app.l2nx.highfive.siege.repository.CastleTrapUpgradeRepository;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class SiegeManager {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static SiegeManager instance;

    private static final String SIEGE_CONFIG_FILE = "./config/Siege.ini";

    private Int2ObjectMap<List<TowerSpawn>> controlTowers = Int2ObjectMaps.emptyMap();
    private Int2ObjectMap<List<TowerSpawn>> flameTowers = Int2ObjectMaps.emptyMap();

    private int siegeCycle = 2;

    private int attackerMaxClans = 500;

    private int attackerRespawnDelay = 0; // ms

    private int defenderMaxClans = 500;

    private int flagMaxCount = 1;

    private int siegeClanMinLevel = 5;

    private int siegeLength = 120; // minutes

    private int bloodAllianceReward = 0;

    // The side of every registered clan by clan handle, per castle, in registration order; a castle nobody registered
    // for has no entry.
    private final Int2ObjectMap<Map<Integer, SiegeClanType>> siegeClans = new Int2ObjectLinkedOpenHashMap<>();

    // By castle; taken out when the siege stands again.
    private final Int2ObjectMap<InterruptedSiege> interrupted = new Int2ObjectLinkedOpenHashMap<>();

    private final CastleSiegeClanRepository siegeClanRepository;
    private final CastleTrapUpgradeRepository trapUpgradeRepository;
    private final CastleSiegeRepository courseRepository;
    private final CastleSiegeRuinRepository ruinRepository;
    private final CastleSiegeHeadquartersRepository headquartersRepository;
    private final JdbcAggregateOperations template;

    public SiegeManager(
            CastleSiegeClanRepository siegeClanRepository,
            CastleTrapUpgradeRepository trapUpgradeRepository,
            CastleSiegeRepository courseRepository,
            CastleSiegeRuinRepository ruinRepository,
            CastleSiegeHeadquartersRepository headquartersRepository,
            JdbcAggregateOperations template) {
        this.siegeClanRepository = siegeClanRepository;
        this.trapUpgradeRepository = trapUpgradeRepository;
        this.courseRepository = courseRepository;
        this.ruinRepository = ruinRepository;
        this.headquartersRepository = headquartersRepository;
        this.template = template;
        instance = this;
    }

    public void addSiegeSkills(Player character) {
        WorldPartition.assertOwner();
        Skills.grant(
                character,
                SkillSource.SIEGE,
                List.of(SkillData.getInstance()
                        .getSiegeSkills(
                                Ranks.isNoble(character), character.getClan().getCastleId() > 0)));
    }

    public boolean checkIsRegistered(Clan clan, int castleid) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return false;
        }

        if (clan.getCastleId() > 0) {
            return true;
        }

        return getSiegeClans(castleid).containsKey(clan.getId());
    }

    public void removeSiegeSkills(Player character) {
        WorldPartition.assertOwner();
        Skills.revoke(character, SkillSource.SIEGE);
    }

    /** Reads the siege tables once; the rows read become the first saved-rows of each castle's siege aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final Map<Integer, List<CastleSiegeClan>> storedClans = siegeClanRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        final Map<Integer, List<CastleTrapUpgrade>> storedTraps = trapUpgradeRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        for (List<CastleSiegeClan> rows : storedClans.values()) {
            for (CastleSiegeClan row : rows) {
                registrations(row.id().castleId())
                        .put(IdManager.getInstance().handleOf(row.id().clanId()), row.side());
            }
        }

        final Map<Integer, List<CastleSiegeRuin>> storedRuins = ruinRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        final Map<Integer, List<CastleSiegeHeadquarters>> storedHeadquarters = headquartersRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        interrupted.clear();
        for (CastleSiege course : courseRepository.findAll()) {
            interrupted.put(
                    course.castleId(),
                    InterruptedSiege.builder()
                            .course(course)
                            .ruins(storedRuins.getOrDefault(course.castleId(), List.of()))
                            .headquarters(storedHeadquarters.getOrDefault(course.castleId(), List.of()))
                            .build());
        }

        final ConfigReader siegeConfig = new ConfigReader(SIEGE_CONFIG_FILE);

        siegeCycle = siegeConfig.getInt("SiegeCycle", 2);
        attackerMaxClans = siegeConfig.getInt("AttackerMaxClans", 500);
        attackerRespawnDelay = siegeConfig.getInt("AttackerRespawn", 0);
        defenderMaxClans = siegeConfig.getInt("DefenderMaxClans", 500);
        flagMaxCount = siegeConfig.getInt("MaxFlags", 1);
        siegeClanMinLevel = siegeConfig.getInt("SiegeClanMinLevel", 5);
        siegeLength = siegeConfig.getInt("SiegeLength", 120);
        bloodAllianceReward = siegeConfig.getInt("BloodAllianceReward", 1);

        final Int2ObjectMap<List<TowerSpawn>> loadedControlTowers = new Int2ObjectLinkedOpenHashMap<>();
        final Int2ObjectMap<List<TowerSpawn>> loadedFlameTowers = new Int2ObjectLinkedOpenHashMap<>();
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            final List<TowerSpawn> controlTowers = new ArrayList<>();
            for (int i = 1; i < 0xFF; i++) {
                final String configKey = castle.getName() + "ControlTower" + i;
                if (!siegeConfig.containsKey(configKey)) {
                    break;
                }

                final StringTokenizer st = new StringTokenizer(siegeConfig.getString(configKey, ""), ",");
                try {
                    final int x = Integer.parseInt(st.nextToken());
                    final int y = Integer.parseInt(st.nextToken());
                    final int z = Integer.parseInt(st.nextToken());
                    final int npcId = Integer.parseInt(st.nextToken());

                    controlTowers.add(new TowerSpawn(npcId, new Location(x, y, z)));
                } catch (Exception e) {
                    log.warn("Error while loading control tower(s) for {} castle.", castle.getName());
                }
            }

            final List<TowerSpawn> flameTowers = new ArrayList<>();
            for (int i = 1; i < 0xFF; i++) {
                final String configKey = castle.getName() + "FlameTower" + i;
                if (!siegeConfig.containsKey(configKey)) {
                    break;
                }

                final StringTokenizer st = new StringTokenizer(siegeConfig.getString(configKey, ""), ",");
                try {
                    final int x = Integer.parseInt(st.nextToken());
                    final int y = Integer.parseInt(st.nextToken());
                    final int z = Integer.parseInt(st.nextToken());
                    final int npcId = Integer.parseInt(st.nextToken());
                    final List<Integer> zoneList = new ArrayList<>();

                    while (st.hasMoreTokens()) {
                        zoneList.add(Integer.parseInt(st.nextToken()));
                    }

                    flameTowers.add(new TowerSpawn(npcId, new Location(x, y, z), zoneList));
                } catch (Exception e) {
                    log.warn("Error while loading flame tower(s) for {} castle.", castle.getName());
                }
            }

            loadedControlTowers.put(castle.getResidenceId(), List.copyOf(controlTowers));
            loadedFlameTowers.put(castle.getResidenceId(), List.copyOf(flameTowers));
            final MercTicketManager mercTickets = MercTicketManager.getInstance();
            mercTickets.setMaxAllowedMerc(
                    castle.getResidenceId(),
                    siegeConfig.getInt(
                            castle.getName() + "MaxMercenaries",
                            mercTickets.getMaxAllowedMerc(castle.getResidenceId())));

            final List<CastleTrapUpgrade> traps = storedTraps.getOrDefault(castle.getResidenceId(), List.of());
            if (castle.getOwnerId() != 0) {
                for (CastleTrapUpgrade upgrade : traps) {
                    flameTowers.get(upgrade.id().towerIndex()).setUpgradeLevel(upgrade.trapLevel());
                }
            }
        }

        controlTowers = Int2ObjectMaps.unmodifiable(loadedControlTowers);
        flameTowers = Int2ObjectMaps.unmodifiable(loadedFlameTowers);
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            final int castleId = castle.getResidenceId();
            WorldPartition.writeBehind()
                    .register(new CastleSiegeAggregate(
                            AggregateIds.named(CastleSiegeAggregate.TYPE, castleId),
                            List.of(
                                    part(
                                            "castle_siege_clans",
                                            storedClans.getOrDefault(castleId, List.of()),
                                            () -> siegeClanRows(castleId),
                                            CastleSiegeClan::id,
                                            () -> siegeClanRepository.findAllByCastleId(castleId)),
                                    part(
                                            "castle_trap_upgrades",
                                            storedTraps.getOrDefault(castleId, List.of()),
                                            () -> trapUpgradeRows(castleId),
                                            CastleTrapUpgrade::id,
                                            () -> trapUpgradeRepository.findAllByCastleId(castleId)),
                                    part(
                                            "castle_sieges",
                                            Stream.ofNullable(interrupted.get(castleId))
                                                    .map(InterruptedSiege::course)
                                                    .toList(),
                                            () -> courseRows(castle),
                                            CastleSiege::castleId,
                                            () -> courseRepository.findById(castleId).stream()
                                                    .toList()),
                                    part(
                                            "castle_siege_ruins",
                                            storedRuins.getOrDefault(castleId, List.of()),
                                            () -> ruinRows(castle),
                                            CastleSiegeRuin::id,
                                            () -> ruinRepository.findAllByCastleId(castleId)),
                                    part(
                                            "castle_siege_headquarters",
                                            storedHeadquarters.getOrDefault(castleId, List.of()),
                                            () -> headquartersRows(castle),
                                            CastleSiegeHeadquarters::id,
                                            () -> headquartersRepository.findAllByCastleId(castleId)))));
        }
    }

    private <K, R> AggregatePart<K, R> part(
            String table, List<R> loaded, Supplier<List<R>> current, Function<R, K> key, Supplier<List<R>> stored) {
        return AggregatePart.keyed(table, loaded, current, key, new TemplatePartWriter<>(template), stored);
    }

    public int getSiegeCycle() {
        WorldPartition.assertOwner();
        return siegeCycle;
    }

    public int getAttackerMaxClans() {
        WorldPartition.assertOwner();
        return attackerMaxClans;
    }

    public int getAttackerRespawnDelay() {
        WorldPartition.assertOwner();
        return attackerRespawnDelay;
    }

    public int getDefenderMaxClans() {
        WorldPartition.assertOwner();
        return defenderMaxClans;
    }

    public int getFlagMaxCount() {
        WorldPartition.assertOwner();
        return flagMaxCount;
    }

    public int getSiegeClanMinLevel() {
        WorldPartition.assertOwner();
        return siegeClanMinLevel;
    }

    public int getSiegeLength() {
        WorldPartition.assertOwner();
        return siegeLength;
    }

    public int getBloodAllianceReward() {
        WorldPartition.assertOwner();
        return bloodAllianceReward;
    }

    public List<TowerSpawn> getControlTowers(int castleId) {
        WorldPartition.assertOwner();
        return controlTowers.get(castleId);
    }

    public List<TowerSpawn> getFlameTowers(int castleId) {
        WorldPartition.assertOwner();
        return flameTowers.get(castleId);
    }

    public Siege getSiege(ILocational loc) {
        WorldPartition.assertOwner();
        return getSiege(loc.getX(), loc.getY(), loc.getZ());
    }

    public Siege getSiege(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getSiege(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public Siege getSiege(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            if (castle.getSiege().checkIfInZone(x, y, z)) {
                return castle.getSiege();
            }
        }

        return null;
    }

    public List<Siege> getSieges() {
        WorldPartition.assertOwner();
        final List<Siege> sieges = new ArrayList<>();
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            sieges.add(castle.getSiege());
        }

        return sieges;
    }

    /** A clan no longer in the clan table has no row: its rows go with the clan's. */
    public List<CastleSiegeClan> siegeClanRows(int castleId) {
        WorldPartition.assertOwner();
        final List<CastleSiegeClan> rows = new ArrayList<>();
        getSiegeClans(castleId)
                .forEach((clanId, side) -> ClanTable.getInstance()
                        .findPersistentId(clanId)
                        .ifPresent(id -> rows.add(CastleSiegeClan.builder()
                                .id(new CastleSiegeClan.Key(castleId, id))
                                .side(side)
                                .build())));
        return rows;
    }

    /** A flame tower without an upgrade has no row. */
    public List<CastleTrapUpgrade> trapUpgradeRows(int castleId) {
        WorldPartition.assertOwner();
        final List<TowerSpawn> towers = flameTowers.get(castleId);
        final List<CastleTrapUpgrade> rows = new ArrayList<>();
        for (int i = 0; i < towers.size(); i++) {
            if (towers.get(i).getUpgradeLevel() > 0) {
                rows.add(CastleTrapUpgrade.builder()
                        .id(new CastleTrapUpgrade.Key(castleId, i))
                        .trapLevel(towers.get(i).getUpgradeLevel())
                        .build());
            }
        }

        return rows;
    }

    /** The siege the server went down in, {@code null} when there was none or it stands again. */
    public InterruptedSiege getInterrupted(int castleId) {
        WorldPartition.assertOwner();
        return interrupted.get(castleId);
    }

    /** It stands again, or is over: from now on the siege itself tells what is stored of it. */
    public void takeUpInterrupted(int castleId) {
        WorldPartition.assertOwner();
        interrupted.remove(castleId);
    }

    public List<CastleSiege> courseRows(Castle castle) {
        WorldPartition.assertOwner();
        final InterruptedSiege stored = interrupted.get(castle.getResidenceId());
        return stored != null
                ? List.of(stored.course())
                : castle.getSiege().courseRow().stream().toList();
    }

    public List<CastleSiegeRuin> ruinRows(Castle castle) {
        WorldPartition.assertOwner();
        final InterruptedSiege stored = interrupted.get(castle.getResidenceId());
        return stored != null ? stored.ruins() : castle.getSiege().ruinRows();
    }

    public List<CastleSiegeHeadquarters> headquartersRows(Castle castle) {
        WorldPartition.assertOwner();
        final InterruptedSiege stored = interrupted.get(castle.getResidenceId());
        return stored != null ? stored.headquarters() : castle.getSiege().headquartersRows();
    }

    /** @return the side of every registered clan by clan handle, in registration order */
    public Map<Integer, SiegeClanType> getSiegeClans(int castleId) {
        WorldPartition.assertOwner();
        return new LinkedHashMap<>(siegeClans.getOrDefault(castleId, Map.of()));
    }

    private Map<Integer, SiegeClanType> registrations(int castleId) {
        return siegeClans.computeIfAbsent(castleId, id -> new LinkedHashMap<>());
    }

    /** @return {@code false} when the clan is registered for the castle already */
    public boolean saveSiegeClan(int castleId, int clanId, SiegeClanType side) {
        WorldPartition.assertOwner();
        return registrations(castleId).putIfAbsent(clanId, side) == null;
    }

    /** @return {@code false} when the clan is not registered for the castle */
    public boolean updateSiegeClanSide(int castleId, int clanId, SiegeClanType side) {
        WorldPartition.assertOwner();
        return registrations(castleId).replace(clanId, side) != null;
    }

    public void deleteSiegeClan(int castleId, int clanId) {
        WorldPartition.assertOwner();
        registrations(castleId).remove(clanId);
    }

    /** @param clanId the castle owner, whose registrations at every castle go too; 0 for none */
    public void deleteSiegeClans(int castleId, int clanId) {
        WorldPartition.assertOwner();
        registrations(castleId).clear();
        if (clanId > 0) {
            siegeClans.values().forEach(clans -> clans.remove(clanId));
        }
    }

    public void deleteSiegeClans(int castleId, SiegeClanType side) {
        WorldPartition.assertOwner();
        registrations(castleId).values().removeIf(registered -> registered == side);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static SiegeManager getInstance() {
        WorldPartition.assertOwner();
        final SiegeManager current = instance;
        if (current == null) {
            throw new IllegalStateException("SiegeManager is used before the Spring context created it.");
        }
        return current;
    }
}
