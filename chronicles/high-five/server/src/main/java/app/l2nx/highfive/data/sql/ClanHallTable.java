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
package app.l2nx.highfive.data.sql;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.entity.residences.ClanHallAggregate;
import app.l2nx.highfive.entity.zone.type.ClanHallZone;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.LegacyValues;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import app.l2nx.highfive.repository.residence.model.ClanHallState;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * @author Steuf
 */
@Slf4j
@Component
@SingleWriter
public class ClanHallTable {
    private static ClanHallTable instance;

    private final Int2ObjectMap<AuctionableHall> clanHalls = new Int2ObjectRBTreeMap<>();
    private final Int2ObjectMap<AuctionableHall> freeClanHalls = new Int2ObjectRBTreeMap<>();
    private final Int2ObjectMap<AuctionableHall> allAuctionableClanHalls = new Int2ObjectRBTreeMap<>();
    private final Int2ObjectMap<ClanHall> allClanHalls = new Int2ObjectRBTreeMap<>();

    private boolean loaded = false;

    public boolean loaded() {
        WorldPartition.assertOwner();
        return loaded;
    }

    public List<AuctionableHall> getClanHalls() {
        WorldPartition.assertOwner();
        return List.copyOf(clanHalls.values());
    }

    public List<AuctionableHall> getFreeClanHalls() {
        WorldPartition.assertOwner();
        return List.copyOf(freeClanHalls.values());
    }

    public List<AuctionableHall> getAllAuctionableClanHalls() {
        WorldPartition.assertOwner();
        return List.copyOf(allAuctionableClanHalls.values());
    }

    private final ClanHallStateRepository stateRepository;
    private final ClanHallFunctionRepository functionRepository;
    private final JdbcAggregateOperations template;

    public ClanHallTable(
            ClanHallStateRepository stateRepository,
            ClanHallFunctionRepository functionRepository,
            JdbcAggregateOperations template) {
        this.stateRepository = stateRepository;
        this.functionRepository = functionRepository;
        this.template = template;
        instance = this;
    }

    /**
     * Runs after the clan hall auctions are loaded (a free hall without an auction gets its NPC auction) and before
     * the siegable halls (they load their functions).
     */
    /** Reads the auctionable hall tables once; the rows read become the first saved-rows of each hall's aggregate. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        functionRepository.deleteOfUnownedHalls();
        final Map<Integer, ClanHallState> states = stateRepository.findAll().stream()
                .collect(Collectors.toMap(ClanHallState::clanHallId, Function.identity()));
        final Map<Integer, List<ClanHallFunctionRow>> functions = functionRepository.findAll().stream()
                .collect(Collectors.groupingBy(row -> row.id().clanHallId()));
        for (ClanHallTemplate hallTemplate : ClanHallData.getInstance().getClanHalls()) {
            final int id = hallTemplate.id();
            final ClanHallState state = states.get(id);
            final StatSet set = new StatSet();
            set.set("id", id);
            set.set("name", hallTemplate.name());
            set.set(
                    "ownerId",
                    (state == null) || (state.ownerClanId() == null)
                            ? 0
                            : IdManager.getInstance().handleOf(state.ownerClanId()));
            set.set("lease", hallTemplate.lease());
            set.set("desc", hallTemplate.description());
            set.set("location", hallTemplate.location());
            set.set("paidUntil", state == null ? 0 : LegacyValues.epochMillisOrZero(state.paidUntil()));
            set.set("grade", hallTemplate.grade());
            set.set("paid", (state != null) && state.paid());
            final List<ClanHallFunctionRow> storedFunctions = functions.getOrDefault(id, List.of());
            final AuctionableHall ch = new AuctionableHall(set, storedFunctions);
            ch.releaseUnloadedOwner();
            WorldPartition.writeBehind().register(aggregate(ch, state, storedFunctions));
            allAuctionableClanHalls.put(id, ch);
            addClanHall(ch);

            if (ch.getOwnerId() > 0) {
                clanHalls.put(id, ch);
                continue;
            }

            freeClanHalls.put(id, ch);

            if ((ClanHallAuctionManager.getInstance().getAuction(id) == null)
                    && (hallTemplate.auctionStartingBid() != null)) {
                ClanHallAuctionManager.getInstance().initNPC(id);
            }
        }

        log.info("Loaded {} clan halls", clanHalls.size());
        log.info("Loaded {} free clan halls", freeClanHalls.size());
        loaded = true;
    }

    private ClanHallAggregate aggregate(
            AuctionableHall hall, ClanHallState state, List<ClanHallFunctionRow> functions) {
        final int id = hall.getId();
        return new ClanHallAggregate(
                hall.getPersistentId(),
                List.of(
                        AggregatePart.keyed(
                                "clan_hall_states",
                                state == null ? List.of() : List.of(state),
                                hall::stateRows,
                                ClanHallState::clanHallId,
                                new TemplatePartWriter<>(template),
                                () -> stateRepository.findById(id).stream().toList()),
                        AggregatePart.keyed(
                                "clan_hall_functions",
                                functions,
                                hall::functionRows,
                                ClanHallFunctionRow::id,
                                new TemplatePartWriter<>(template),
                                () -> functionRepository.findAllByClanHallId(id))));
    }

    public void addClanHall(ClanHall hall) {
        WorldPartition.assertOwner();
        allClanHalls.put(hall.getId(), hall);
    }

    public boolean isFree(int chId) {
        WorldPartition.assertOwner();
        return freeClanHalls.containsKey(chId);
    }

    public void setFree(int chId) {
        WorldPartition.assertOwner();
        freeClanHalls.put(chId, clanHalls.get(chId));
        ClanTable.getInstance().getClan(freeClanHalls.get(chId).getOwnerId()).setHideoutId(0);
        freeClanHalls.get(chId).free();
        clanHalls.remove(chId);
    }

    public void setOwner(int chId, Clan clan) {
        WorldPartition.assertOwner();
        if (!clanHalls.containsKey(chId)) {
            clanHalls.put(chId, freeClanHalls.get(chId));
            freeClanHalls.remove(chId);
        } else {
            clanHalls.get(chId).free();
        }

        ClanTable.getInstance().getClan(clan.getId()).setHideoutId(chId);
        clanHalls.get(chId).setOwner(clan);
    }

    public ClanHall getClanHallById(int clanHallId) {
        WorldPartition.assertOwner();
        return allClanHalls.get(clanHallId);
    }

    public AuctionableHall getAuctionableHallById(int clanHallId) {
        WorldPartition.assertOwner();
        return allAuctionableClanHalls.get(clanHallId);
    }

    public ClanHall getClanHall(int x, int y, int z) {
        WorldPartition.assertOwner();
        for (ClanHall temp : allClanHalls.values()) {
            if (temp.checkIfInZone(x, y, z)) {
                return temp;
            }
        }

        return null;
    }

    public ClanHall getClanHall(WorldObject activeObject) {
        WorldPartition.assertOwner();
        return getClanHall(activeObject.getX(), activeObject.getY(), activeObject.getZ());
    }

    public AuctionableHall getNearbyClanHall(int x, int y, int maxDist) {
        WorldPartition.assertOwner();
        ClanHallZone zone = null;
        for (AuctionableHall ch : clanHalls.values()) {
            zone = ch.getZone();
            if ((zone != null) && (zone.getDistanceToZone(x, y) < maxDist)) {
                return ch;
            }
        }

        for (AuctionableHall ch : freeClanHalls.values()) {
            zone = ch.getZone();
            if ((zone != null) && (zone.getDistanceToZone(x, y) < maxDist)) {
                return ch;
            }
        }

        return null;
    }

    public ClanHall getNearbyAbstractHall(int x, int y, int maxDist) {
        WorldPartition.assertOwner();
        ClanHallZone zone = null;
        for (ClanHall ch : allClanHalls.values()) {
            zone = ch.getZone();
            if ((zone != null) && (zone.getDistanceToZone(x, y) < maxDist)) {
                return ch;
            }
        }

        return null;
    }

    public AuctionableHall getClanHallByOwner(Clan clan) {
        WorldPartition.assertOwner();
        for (AuctionableHall ch : clanHalls.values()) {
            if (clan.getId() == ch.getOwnerId()) {
                return ch;
            }
        }

        return null;
    }

    public ClanHall getAbstractHallByOwner(Clan clan) {
        WorldPartition.assertOwner();
        // Separate loops to avoid iterating over free clan halls.
        for (AuctionableHall ch : clanHalls.values()) {
            if (clan.getId() == ch.getOwnerId()) {
                return ch;
            }
        }

        for (SiegableHall ch :
                CHSiegeManager.getInstance().getConquerableHalls().values()) {
            if (clan.getId() == ch.getOwnerId()) {
                return ch;
            }
        }

        return null;
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static ClanHallTable getInstance() {
        WorldPartition.assertOwner();
        final ClanHallTable current = instance;
        if (current == null) {
            throw new IllegalStateException("ClanHallTable is used before the Spring context created it.");
        }
        return current;
    }
}
