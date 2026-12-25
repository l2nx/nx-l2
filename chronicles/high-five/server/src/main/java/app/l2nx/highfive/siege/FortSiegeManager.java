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
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.loot.PickUpRule;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.CombatFlag;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.FortSpawnHolder;
import app.l2nx.highfive.mechanics.siege.InterruptedFortSiege;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.FortSiegeCourseRepository;
import app.l2nx.highfive.repository.siege.FortSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.FortSiegeRuinRepository;
import app.l2nx.highfive.repository.siege.model.FortSiegeCourse;
import app.l2nx.highfive.repository.siege.model.FortSiegeHeadquarters;
import app.l2nx.highfive.repository.siege.model.FortSiegeRuin;
import app.l2nx.highfive.siege.repository.FortSiegeClan;
import app.l2nx.highfive.siege.repository.FortSiegeClanRepository;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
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
public class FortSiegeManager implements PickUpRule {
    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static FortSiegeManager instance;

    private static final String FORTSIEGE_CONFIG_FILE = "./config/FortSiege.ini";

    private int attackerMaxClans = 500;

    private Int2ObjectMap<List<FortSpawnHolder>> commanderSpawnList;
    private Int2ObjectMap<List<CombatFlag>> flagList;
    private boolean justToTerritory = true;

    private int flagMaxCount = 1;

    private int siegeClanMinLevel = 4;

    private int siegeLength = 60; // minutes

    private int countDownLength = 10; // minutes

    private int suspiciousMerchantRespawnDelay = 180; // minutes

    private final List<FortSiege> sieges = new ArrayList<>();

    // The handles of the registered clans per fort, in registration order; a fort nobody registered for has no entry.
    private final Int2ObjectMap<Set<Integer>> siegeClans = new Int2ObjectLinkedOpenHashMap<>();

    // By fort; taken out when the siege stands again.
    private final Int2ObjectMap<InterruptedFortSiege> interrupted = new Int2ObjectLinkedOpenHashMap<>();

    private final FortSiegeClanRepository siegeClanRepository;
    private final FortSiegeCourseRepository courseRepository;
    private final FortSiegeRuinRepository ruinRepository;
    private final FortSiegeHeadquartersRepository headquartersRepository;
    private final JdbcAggregateOperations template;

    public FortSiegeManager(
            FortSiegeClanRepository siegeClanRepository,
            FortSiegeCourseRepository courseRepository,
            FortSiegeRuinRepository ruinRepository,
            FortSiegeHeadquartersRepository headquartersRepository,
            JdbcAggregateOperations template) {
        this.siegeClanRepository = siegeClanRepository;
        this.courseRepository = courseRepository;
        this.ruinRepository = ruinRepository;
        this.headquartersRepository = headquartersRepository;
        this.template = template;
        instance = this;
    }

    public boolean checkIsRegistered(Clan clan, int fortid) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return false;
        }

        return siegeClans.getOrDefault(fortid, Set.of()).contains(clan.getId());
    }

    /** Reads the fort siege clans once; the rows read become the first saved-rows of each fort's siege aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final Map<Integer, List<FortSiegeClan>> stored = siegeClanRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().fortId()));
        stored.forEach((fortId, rows) -> rows.forEach(row -> registrations(fortId)
                .add(IdManager.getInstance().handleOf(row.id().clanId()))));
        final Map<Integer, List<FortSiegeRuin>> storedRuins = ruinRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().fortId()));
        final Map<Integer, List<FortSiegeHeadquarters>> storedHeadquarters = headquartersRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().fortId()));
        interrupted.clear();
        for (FortSiegeCourse course : courseRepository.findAll()) {
            interrupted.put(
                    course.fortId(),
                    InterruptedFortSiege.builder()
                            .course(course)
                            .ruins(storedRuins.getOrDefault(course.fortId(), List.of()))
                            .headquarters(storedHeadquarters.getOrDefault(course.fortId(), List.of()))
                            .build());
        }
        for (Fort fort : FortManager.getInstance().getForts()) {
            final int fortId = fort.getResidenceId();
            WorldPartition.writeBehind()
                    .register(new FortSiegeAggregate(
                            AggregateIds.named(FortSiegeAggregate.TYPE, fortId),
                            List.of(
                                    part(
                                            "fort_siege_clans",
                                            stored.getOrDefault(fortId, List.of()),
                                            () -> siegeClanRows(fortId),
                                            FortSiegeClan::id,
                                            () -> siegeClanRepository.findAllByFortId(fortId)),
                                    part(
                                            "fort_sieges",
                                            Stream.ofNullable(interrupted.get(fortId))
                                                    .map(InterruptedFortSiege::course)
                                                    .toList(),
                                            () -> courseRows(fort),
                                            FortSiegeCourse::fortId,
                                            () -> courseRepository.findById(fortId).stream()
                                                    .toList()),
                                    part(
                                            "fort_siege_ruins",
                                            storedRuins.getOrDefault(fortId, List.of()),
                                            () -> ruinRows(fort),
                                            FortSiegeRuin::id,
                                            () -> ruinRepository.findAllByFortId(fortId)),
                                    part(
                                            "fort_siege_headquarters",
                                            storedHeadquarters.getOrDefault(fortId, List.of()),
                                            () -> headquartersRows(fort),
                                            FortSiegeHeadquarters::id,
                                            () -> headquartersRepository.findAllByFortId(fortId)))));
        }

        final Properties siegeSettings = new Properties();
        final File file = new File(FORTSIEGE_CONFIG_FILE);
        try (InputStream is = new FileInputStream(file)) {
            siegeSettings.load(is);
        } catch (Exception e) {
            log.warn("Error while loading Fort Siege Manager settings!", e);
        }

        justToTerritory = Boolean.parseBoolean(siegeSettings.getProperty("JustToTerritory", "true"));
        attackerMaxClans = Integer.decode(siegeSettings.getProperty("AttackerMaxClans", "500"));
        flagMaxCount = Integer.decode(siegeSettings.getProperty("MaxFlags", "1"));
        siegeClanMinLevel = Integer.decode(siegeSettings.getProperty("SiegeClanMinLevel", "4"));
        siegeLength = Integer.decode(siegeSettings.getProperty("SiegeLength", "60"));
        countDownLength = Integer.decode(siegeSettings.getProperty("CountDownLength", "10"));
        suspiciousMerchantRespawnDelay =
                Integer.decode(siegeSettings.getProperty("SuspiciousMerchantRespawnDelay", "180"));

        final Int2ObjectMap<List<FortSpawnHolder>> loadedCommanderSpawns = new Int2ObjectLinkedOpenHashMap<>();
        final Int2ObjectMap<List<CombatFlag>> loadedFlags = new Int2ObjectLinkedOpenHashMap<>();
        for (Fort fort : FortManager.getInstance().getForts()) {
            final List<FortSpawnHolder> commanderSpawns = new ArrayList<>();
            final List<CombatFlag> flagSpawns = new ArrayList<>();
            for (int i = 1; i < 5; i++) {
                final String spawnParams =
                        siegeSettings.getProperty(fort.getName().replace(" ", "") + "Commander" + i, "");
                if (spawnParams.isEmpty()) {
                    break;
                }

                final StringTokenizer st = new StringTokenizer(spawnParams.trim(), ",");

                try {
                    final int x = Integer.parseInt(st.nextToken());
                    final int y = Integer.parseInt(st.nextToken());
                    final int z = Integer.parseInt(st.nextToken());
                    final int heading = Integer.parseInt(st.nextToken());
                    final int npcId = Integer.parseInt(st.nextToken());
                    commanderSpawns.add(new FortSpawnHolder(fort.getResidenceId(), x, y, z, heading, npcId, i));
                } catch (Exception e) {
                    log.warn("Error while loading commander(s) for {} fort.", fort.getName());
                }
            }

            loadedCommanderSpawns.put(fort.getResidenceId(), List.copyOf(commanderSpawns));

            for (int i = 1; i < 4; i++) {
                final String _spawnParams =
                        siegeSettings.getProperty(fort.getName().replace(" ", "") + "Flag" + i, "");
                if (_spawnParams.isEmpty()) {
                    break;
                }

                final StringTokenizer st = new StringTokenizer(_spawnParams.trim(), ",");

                try {
                    final int x = Integer.parseInt(st.nextToken());
                    final int y = Integer.parseInt(st.nextToken());
                    final int z = Integer.parseInt(st.nextToken());
                    final int flagId = Integer.parseInt(st.nextToken());
                    flagSpawns.add(new CombatFlag(fort.getResidenceId(), x, y, z, 0, flagId));
                } catch (Exception e) {
                    log.warn("Error while loading flag(s) for {} fort.", fort.getName());
                }
            }

            loadedFlags.put(fort.getResidenceId(), List.copyOf(flagSpawns));
        }

        commanderSpawnList = Int2ObjectMaps.unmodifiable(loadedCommanderSpawns);
        flagList = Int2ObjectMaps.unmodifiable(loadedFlags);
    }

    public int getAttackerMaxClans() {
        WorldPartition.assertOwner();
        return attackerMaxClans;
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

    public int getCountDownLength() {
        WorldPartition.assertOwner();
        return countDownLength;
    }

    public int getSuspiciousMerchantRespawnDelay() {
        WorldPartition.assertOwner();
        return suspiciousMerchantRespawnDelay;
    }

    public List<FortSiege> getSieges() {
        WorldPartition.assertOwner();
        return List.copyOf(sieges);
    }

    public List<FortSpawnHolder> getCommanderSpawnList(int fortId) {
        WorldPartition.assertOwner();
        return commanderSpawnList.get(fortId);
    }

    public List<CombatFlag> getFlagList(int fortId) {
        WorldPartition.assertOwner();
        return flagList.get(fortId);
    }

    public boolean canRegisterJustTerritory() {
        WorldPartition.assertOwner();
        return justToTerritory;
    }

    public FortSiege getSiege(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getSiege(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public FortSiege getSiege(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (Fort fort : FortManager.getInstance().getForts()) {
            if (fort.getSiege().checkIfInZone(x, y, z)) {
                return fort.getSiege();
            }
        }

        return null;
    }

    public void addSiege(FortSiege fortSiege) {
        WorldPartition.assertOwner();
        sieges.add(fortSiege);
    }

    public boolean isCombat(int itemId) {
        WorldPartition.assertOwner();
        return itemId == 9819;
    }

    @Override
    public boolean covers(int itemTemplateId) {
        WorldPartition.assertOwner();
        return isCombat(itemTemplateId);
    }

    @Override
    public ViewEvent refusal(Player player, Item flag) {
        WorldPartition.assertOwner();
        if (!player.isClanLeader()) {
            return ServerTextShown.of(ServerText.FLAG_ONLY_FOR_CLAN_LEADER);
        }

        final Fort fort = FortManager.getInstance().getFort(player);
        if (CombatFlags.isHeldBy(player)
                || (fort == null)
                || (fort.getSiege().getAttackerClan(player.getClan()) == null)) {
            return MessageShown.builder(MessageKey.YOU_HAVE_FAILED_TO_PICK_UP_S1)
                    .item(flag.getId())
                    .build();
        }
        if (!fort.getSiege().isInProgress()) {
            return MessageShown.builder(MessageKey.THE_FORTRESS_BATTLE_OF_S1_HAS_FINISHED)
                    .item(flag.getId())
                    .build();
        }
        return player.isMounted()
                ? MessageShown.of(MessageKey.YOU_DO_NOT_MEET_THE_REQUIRED_CONDITION_TO_EQUIP_THAT_ITEM)
                : null;
    }

    @Override
    public void pickedUp(Player player, Item flag) {
        WorldPartition.assertOwner();
        final Fort fort = FortManager.getInstance().getFort(player);
        for (CombatFlag known : flagList.get(fort.getResidenceId())) {
            if ((known.lying() != null) && (known.lying().item() == flag)) {
                known.activate(player, flag);
            }
        }
        fort.getSiege()
                .announceToPlayer(MessageShown.builder(MessageKey.C1_HAS_ACQUIRED_THE_FLAG)
                        .text(player.getName())
                        .build());
    }

    public void dropCombatFlag(Player player, int fortId) {
        WorldPartition.assertOwner();
        final Fort fort = FortManager.getInstance().getFortById(fortId);
        for (CombatFlag cf : flagList.get(fort.getResidenceId())) {
            if (cf.getPlayerObjectId() == player.getObjectId()) {
                cf.dropIt();
                if (fort.getSiege().isInProgress()) {
                    cf.spawnMe();
                }
            }
        }
    }

    public List<Integer> findSiegeClanIds(int fortId) {
        WorldPartition.assertOwner();
        return List.copyOf(siegeClans.getOrDefault(fortId, Set.of()));
    }

    /** A clan no longer in the clan table has no row: its rows go with the clan's. */
    public List<FortSiegeClan> siegeClanRows(int fortId) {
        WorldPartition.assertOwner();
        final List<FortSiegeClan> rows = new ArrayList<>();
        siegeClans
                .getOrDefault(fortId, Set.of())
                .forEach(clanId -> ClanTable.getInstance()
                        .findPersistentId(clanId)
                        .ifPresent(id -> rows.add(new FortSiegeClan(new FortSiegeClan.Key(fortId, id)))));
        return rows;
    }

    private Set<Integer> registrations(int fortId) {
        return siegeClans.computeIfAbsent(fortId, id -> new LinkedHashSet<>());
    }

    private <K, R> AggregatePart<K, R> part(
            String table, List<R> loaded, Supplier<List<R>> current, Function<R, K> key, Supplier<List<R>> stored) {
        return AggregatePart.keyed(table, loaded, current, key, new TemplatePartWriter<>(template), stored);
    }

    /** The siege the server went down in, {@code null} when there was none or it stands again. */
    public InterruptedFortSiege getInterrupted(int fortId) {
        WorldPartition.assertOwner();
        return interrupted.get(fortId);
    }

    /** It stands again, or is over: from now on the siege itself tells what is stored of it. */
    public void takeUpInterrupted(int fortId) {
        WorldPartition.assertOwner();
        interrupted.remove(fortId);
    }

    public List<FortSiegeCourse> courseRows(Fort fort) {
        WorldPartition.assertOwner();
        final InterruptedFortSiege stored = interrupted.get(fort.getResidenceId());
        return stored != null
                ? List.of(stored.course())
                : fort.getSiege().courseRow().stream().toList();
    }

    public List<FortSiegeRuin> ruinRows(Fort fort) {
        WorldPartition.assertOwner();
        final InterruptedFortSiege stored = interrupted.get(fort.getResidenceId());
        return stored != null ? stored.ruins() : fort.getSiege().ruinRows();
    }

    public List<FortSiegeHeadquarters> headquartersRows(Fort fort) {
        WorldPartition.assertOwner();
        final InterruptedFortSiege stored = interrupted.get(fort.getResidenceId());
        return stored != null ? stored.headquarters() : fort.getSiege().headquartersRows();
    }

    /** @return {@code false} when the clan is registered for the fort already */
    public boolean saveSiegeClan(int fortId, int clanId) {
        WorldPartition.assertOwner();
        final boolean added = registrations(fortId).add(clanId);
        if (added) {
            WorldPartition.writeBehind().join(AggregateIds.named(FortSiegeAggregate.TYPE, fortId));
        }
        return added;
    }

    public void deleteSiegeClan(int fortId, int clanId) {
        WorldPartition.assertOwner();
        registrations(fortId).remove(clanId);
    }

    public void deleteSiegeClans(int fortId) {
        WorldPartition.assertOwner();
        registrations(fortId).clear();
        WorldPartition.writeBehind().join(AggregateIds.named(FortSiegeAggregate.TYPE, fortId));
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static FortSiegeManager getInstance() {
        WorldPartition.assertOwner();
        final FortSiegeManager current = instance;
        if (current == null) {
            throw new IllegalStateException("FortSiegeManager is used before the Spring context created it.");
        }
        return current;
    }
}
