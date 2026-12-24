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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.CastleAggregate;
import app.l2nx.highfive.mechanics.siege.StoredCastle;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.residence.CastleDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.CastleFunctionRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.repository.residence.model.CastleDoorUpgrade;
import app.l2nx.highfive.repository.residence.model.CastleFunctionRow;
import app.l2nx.highfive.repository.residence.model.CastleState;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class CastleManager {
    private static CastleManager instance;

    private List<Castle> castles = List.of();

    private final Int2LongMap castleSiegeDate = new Int2LongLinkedOpenHashMap();

    private static final int[] castleCirclets = {0, 6838, 6835, 6839, 6837, 6840, 6834, 6836, 8182, 8183};

    private final CastleStateRepository stateRepository;
    private final CastleFunctionRepository functionRepository;
    private final CastleDoorUpgradeRepository doorUpgradeRepository;
    private final ItemRepository itemRepository;
    private final JdbcAggregateOperations template;
    private final PlayerPersistenceManager persistence;

    public CastleManager(
            CastleStateRepository stateRepository,
            CastleFunctionRepository functionRepository,
            CastleDoorUpgradeRepository doorUpgradeRepository,
            ItemRepository itemRepository,
            JdbcAggregateOperations template,
            PlayerPersistenceManager persistence) {
        this.stateRepository = stateRepository;
        this.functionRepository = functionRepository;
        this.doorUpgradeRepository = doorUpgradeRepository;
        this.itemRepository = itemRepository;
        this.template = template;
        this.persistence = persistence;
        instance = this;
    }

    public int findNearestCastleIndex(WorldObject obj) {
        WorldPartition.assertOwner();
        return findNearestCastleIndex(obj, Long.MAX_VALUE);
    }

    public int findNearestCastleIndex(WorldObject obj, long maxDistanceValue) {
        WorldPartition.assertOwner();
        int index = getCastleIndex(obj);
        if (index < 0) {
            Castle castle;
            double distance;
            long maxDistance = maxDistanceValue;
            for (int i = 0; i < castles.size(); i++) {
                castle = castles.get(i);
                if (castle == null) {
                    continue;
                }

                distance = castle.getDistance(obj);
                if (maxDistance > distance) {
                    maxDistance = (long) distance;
                    index = i;
                }
            }
        }

        return index;
    }

    public Castle getCastleById(int castleId) {
        WorldPartition.assertOwner();
        for (Castle temp : castles) {
            if (temp.getResidenceId() == castleId) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastleByOwner(Clan clan) {
        WorldPartition.assertOwner();
        if (clan == null) {
            return null;
        }

        for (Castle temp : castles) {
            if (temp.getOwnerId() == clan.getId()) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastle(String name) {
        WorldPartition.assertOwner();
        for (Castle temp : castles) {
            if (temp.getName().equalsIgnoreCase(name.trim())) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastle(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (Castle temp : castles) {
            if (temp.checkIfInZone(x, y, z)) {
                return temp;
            }
        }

        return null;
    }

    public Castle getCastle(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getCastle(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public int getCastleIndex(int castleId) {
        WorldPartition.assertOwner();
        Castle castle;
        for (int i = 0; i < castles.size(); i++) {
            castle = castles.get(i);
            if ((castle != null) && (castle.getResidenceId() == castleId)) {
                return i;
            }
        }

        return -1;
    }

    public int getCastleIndex(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getCastleIndex(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public int getCastleIndex(int x, int y, int z) {
        WorldPartition.assertOwner();
        Castle castle;
        for (int i = 0; i < castles.size(); i++) {
            castle = castles.get(i);
            if ((castle != null) && castle.checkIfInZone(x, y, z)) {
                return i;
            }
        }

        return -1;
    }

    public List<Castle> getCastles() {
        WorldPartition.assertOwner();
        return castles;
    }

    public boolean hasOwnedCastle() {
        WorldPartition.assertOwner();
        boolean hasOwnedCastle = false;
        for (Castle castle : castles) {
            if (castle.getOwnerId() > 0) {
                hasOwnedCastle = true;
                break;
            }
        }

        return hasOwnedCastle;
    }

    public void validateTaxes(int sealStrifeOwner) {
        WorldPartition.assertOwner();
        int maxTax;
        switch (sealStrifeOwner) {
            case SevenSigns.CABAL_DUSK: {
                maxTax = 5;
                break;
            }
            case SevenSigns.CABAL_DAWN: {
                maxTax = 25;
                break;
            }
            default: {
                maxTax = 15;
                break;
            }
        }

        for (Castle castle : castles) {
            if (castle.getTaxPercent() > maxTax) {
                castle.setTaxPercent(maxTax);
            }
        }
    }

    public int getCircletByCastleId(int castleId) {
        WorldPartition.assertOwner();
        if ((castleId > 0) && (castleId < 10)) {
            return castleCirclets[castleId];
        }

        return 0;
    }

    public void removeCirclet(Clan clan, int castleId) {
        WorldPartition.assertOwner();
        try (Snapshot<ClanMember> members = ScratchBuffers.empty()) {
            clan.collectMembers(members);
            for (ClanMember member : members) {
                removeCirclet(member, castleId);
            }
        }
    }

    /** An absent member's circlet is deleted from its rows as a write of that member. */
    public void removeCirclet(ClanMember member, int castleId) {
        WorldPartition.assertOwner();
        if (member == null) {
            return;
        }

        final int circletId = getCircletByCastleId(castleId);
        if (circletId == 0) {
            return;
        }

        final int memberId = member.getObjectId();
        persistence.applyToCharacter(
                memberId,
                player -> removeCirclet(player, circletId),
                characterId -> itemRepository.deleteByOwner(characterId, circletId));
    }

    /** Those of castles the clan of the player does not have: a crash may have come before all former owners lost theirs. */
    public void removeCircletsOfOthers(Player player) {
        WorldPartition.assertOwner();
        final int own = player.getClan() == null ? 0 : player.getClan().getCastleId();
        for (int castleId = 1; castleId < castleCirclets.length; castleId++) {
            if (castleId != own) {
                removeCirclet(player, castleCirclets[castleId]);
            }
        }
    }

    private static void removeCirclet(Player player, int circletId) {
        if (player.getInventory().getItemByItemId(circletId) != null) {
            Items.charge(ItemProcessType.DESTROY, player, circletId, 1, player);
        }
    }

    /** Reads every castle table once; the rows read become the first saved-rows of each castle's aggregate. */
    @StartupPass
    public void loadInstances() {
        WorldPartition.assertOwner();
        stateRepository.resetTaxOfUnownedCastles();
        final Map<Integer, CastleState> states = stateRepository.findAll().stream()
                .collect(Collectors.toMap(CastleState::castleId, Function.identity()));
        final Map<Integer, List<CastleFunctionRow>> functions = functionRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().castleId()));
        final Map<Integer, List<CastleDoorUpgrade>> doorUpgrades =
                doorUpgradeRepository.findAll().stream().collect(Collectors.groupingBy(CastleDoorUpgrade::castleId));
        final List<Castle> loaded = new ArrayList<>();
        for (CastleTemplate castleTemplate : CastleData.getInstance().getCastles()) {
            final int castleId = castleTemplate.id();
            final StoredCastle stored = StoredCastle.builder()
                    .state(states.get(castleId))
                    .functions(functions.getOrDefault(castleId, List.of()))
                    .doorUpgrades(doorUpgrades.getOrDefault(castleId, List.of()))
                    .build();
            final Castle castle = new Castle(castleId, stored);
            loaded.add(castle);
            WorldPartition.writeBehind().register(aggregate(castle, stored));
        }
        castles = List.copyOf(loaded);

        log.info("Loaded {} castles", castles.size());
    }

    private CastleAggregate aggregate(Castle castle, StoredCastle stored) {
        final int castleId = castle.getResidenceId();
        return new CastleAggregate(
                castle.getPersistentId(),
                List.of(
                        part(
                                "castle_states",
                                stored.state() == null ? List.of() : List.of(stored.state()),
                                castle::stateRows,
                                CastleState::castleId,
                                () -> stateRepository.findById(castleId).stream()
                                        .toList()),
                        part(
                                "castle_functions",
                                stored.functions(),
                                castle::functionRows,
                                CastleFunctionRow::id,
                                () -> functionRepository.findAllByCastleId(castleId)),
                        part(
                                "castle_door_upgrades",
                                stored.doorUpgrades(),
                                castle::doorUpgradeRows,
                                CastleDoorUpgrade::doorId,
                                () -> doorUpgradeRepository.findAllByCastleId(castleId))));
    }

    private <K, R> AggregatePart<K, R> part(
            String table, List<R> loaded, Supplier<List<R>> current, Function<R, K> key, Supplier<List<R>> stored) {
        return AggregatePart.keyed(table, loaded, current, key, new TemplatePartWriter<>(template), stored);
    }

    public void activateInstances() {
        WorldPartition.assertOwner();
        for (Castle castle : castles) {
            castle.activateInstance();
        }
    }

    public void registerSiegeDate(int castleId, long siegeDate) {
        WorldPartition.assertOwner();
        castleSiegeDate.put(castleId, siegeDate);
    }

    public int getSiegeDates(long siegeDate) {
        WorldPartition.assertOwner();
        int count = 0;
        final LongIterator dates = castleSiegeDate.values().iterator();
        while (dates.hasNext()) {
            if (Math.abs(dates.nextLong() - siegeDate) < 1000) {
                count++;
            }
        }

        return count;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static CastleManager getInstance() {
        WorldPartition.assertOwner();
        final CastleManager current = instance;
        if (current == null) {
            throw new IllegalStateException("CastleManager is used before the Spring context created it.");
        }
        return current;
    }
}
