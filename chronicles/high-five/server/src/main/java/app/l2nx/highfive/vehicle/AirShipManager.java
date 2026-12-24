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
package app.l2nx.highfive.vehicle;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.entity.actor.instance.ControllableAirShip;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.vehicle.repository.AirshipLicense;
import app.l2nx.highfive.vehicle.repository.AirshipLicensesAggregate;
import app.l2nx.highfive.vehicle.repository.AirshipRepository;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown.Destination;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class AirShipManager {
    private static final UUID AGGREGATE_ID = AggregateIds.named(AirshipLicensesAggregate.TYPE);

    private static AirShipManager instance;

    private static class AirShipTeleportList {
        @Getter
        private final int location;

        @Getter
        private final int[] fuel;

        @Getter
        private final VehiclePathPoint[][] route;

        public AirShipTeleportList(int locationValue, int[] fuelValue, VehiclePathPoint[][] routesValue) {
            location = locationValue;
            fuel = fuelValue;
            route = routesValue;
        }
    }

    private CreatureTemplate airShipTemplate = null;
    private final Int2ObjectMap<StatSet> airShipsInfo = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<AirShip> airShips = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<AirShipTeleportList> teleports = new Int2ObjectLinkedOpenHashMap<>();

    private final AirshipRepository airshipRepository;
    private final JdbcAggregateOperations template;

    public AirShipManager(AirshipRepository airshipRepository, JdbcAggregateOperations template) {
        this.airshipRepository = airshipRepository;
        this.template = template;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        final StatSet npcDat = new StatSet();
        npcDat.set("npcId", 9);
        npcDat.set("level", 0);
        npcDat.set("jClass", "boat");
        npcDat.set("baseShldDef", 0);
        npcDat.set("baseShldRate", 0);
        npcDat.set("baseAccCombat", 38);
        npcDat.set("baseEvasRate", 38);
        npcDat.set("baseCritRate", 38);
        npcDat.set("collisionRadius", 0);
        npcDat.set("collisionHeight", 0);
        npcDat.set("sex", "male");
        npcDat.set("type", "");
        npcDat.set("baseAtkRange", 0);
        npcDat.set("baseMpMax", 0);
        npcDat.set("baseCpMax", 0);
        npcDat.set("rewardExp", 0);
        npcDat.set("rewardSp", 0);
        npcDat.set("basePAtk", 0);
        npcDat.set("baseMAtk", 0);
        npcDat.set("basePAtkSpd", 0);
        npcDat.set("aggroRange", 0);
        npcDat.set("baseMAtkSpd", 0);
        npcDat.set("rhand", 0);
        npcDat.set("lhand", 0);
        npcDat.set("armor", 0);
        npcDat.set("baseWalkSpd", 0);
        npcDat.set("baseRunSpd", 0);
        npcDat.set("name", "AirShip");
        npcDat.set("baseHpMax", 50000);
        npcDat.set("baseHpReg", 3.e-3f);
        npcDat.set("baseMpReg", 3.e-3f);
        npcDat.set("basePDef", 100);
        npcDat.set("baseMDef", 100);
        airShipTemplate = new CreatureTemplate(npcDat);
        loadLicenses();
    }

    public AirShip getNewAirShip(int x, int y, int z, int heading) {
        WorldPartition.assertOwner();
        final AirShip airShip = new AirShip(airShipTemplate);
        airShip.setHeading(heading);
        airShip.setXYZInvisible(x, y, z);
        airShip.spawnMe();
        airShip.getStat().setMoveSpeed(280);
        airShip.getStat().setRotationSpeed(2000);
        return airShip;
    }

    public AirShip getNewAirShip(int x, int y, int z, int heading, int ownerId) {
        WorldPartition.assertOwner();
        final StatSet info = airShipsInfo.get(ownerId);
        if (info == null) {
            return null;
        }

        AirShip airShip = airShips.get(ownerId);
        if (airShip != null) {
            airShip.refreshId();
        } else {
            airShip = new ControllableAirShip(airShipTemplate, ownerId);
            airShips.put(ownerId, airShip);

            airShip.setMaxFuel(600);
            airShip.setFuel(info.getInt("fuel"));
            airShip.getStat().setMoveSpeed(280);
            airShip.getStat().setRotationSpeed(2000);
        }

        airShip.setHeading(heading);
        airShip.setXYZInvisible(x, y, z);
        airShip.spawnMe();
        return airShip;
    }

    public void removeAirShip(AirShip ship) {
        WorldPartition.assertOwner();
        if (ship.getOwnerId() == 0) {
            return;
        }

        final StatSet info = airShipsInfo.get(ship.getOwnerId());
        if (info != null) {
            info.set("fuel", ship.getFuel());
        }
    }

    public boolean hasAirShipLicense(int ownerId) {
        WorldPartition.assertOwner();
        return airShipsInfo.containsKey(ownerId);
    }

    /** Commits with the licence the move takes for it. */
    public void registerLicense(int ownerId) {
        WorldPartition.assertOwner();
        if (airShipsInfo.containsKey(ownerId)) {
            return;
        }

        final StatSet info = new StatSet();
        info.set("fuel", 600);
        airShipsInfo.put(ownerId, info);
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    /**
     * Drops the license and the airship of a dissolved clan; a new clan may get the same handle.
     */
    public void releaseClan(int clanId) {
        WorldPartition.assertOwner();
        airShipsInfo.remove(clanId);
        airShips.remove(clanId);
    }

    public boolean hasAirShip(int ownerId) {
        WorldPartition.assertOwner();
        final AirShip ship = airShips.get(ownerId);
        return (ship != null) && (ship.isSpawned() || ship.isTeleporting());
    }

    public void registerAirShipTeleportList(
            int dockId, int locationId, VehiclePathPoint[][] tp, int[] fuelConsumption) {
        WorldPartition.assertOwner();
        if (tp.length != fuelConsumption.length) {
            return;
        }

        teleports.put(dockId, new AirShipTeleportList(locationId, fuelConsumption, tp));
    }

    public void sendAirShipTeleportList(Player player) {
        WorldPartition.assertOwner();
        if ((player == null) || !player.isInAirShip()) {
            return;
        }

        final AirShip ship = player.getAirShip();
        if (!ship.isCaptain(player) || !ship.isInDock() || ship.isMoving()) {
            return;
        }

        final int dockId = ship.getDockId();
        if (!teleports.containsKey(dockId)) {
            return;
        }

        final AirShipTeleportList all = teleports.get(dockId);
        final List<Destination> destinations = new ArrayList<>(all.getRoute().length);
        for (int i = 0; i < all.getRoute().length; i++) {
            final VehiclePathPoint end = all.getRoute()[i][all.getRoute()[i].length - 1];
            destinations.add(Destination.builder()
                    .number(i - 1)
                    .fuel(all.getFuel()[i])
                    .x(end.getX())
                    .y(end.getY())
                    .z(end.getZ())
                    .build());
        }
        player.tell(new AirshipDestinationsShown(all.getLocation(), destinations));
    }

    public VehiclePathPoint[] getTeleportDestination(int dockId, int index) {
        WorldPartition.assertOwner();
        final AirShipTeleportList all = teleports.get(dockId);
        return (all == null) || (index < -1) || (index >= all.getRoute().length) ? null : all.getRoute()[index + 1];
    }

    public int getFuelConsumption(int dockId, int index) {
        WorldPartition.assertOwner();
        final AirShipTeleportList all = teleports.get(dockId);
        return (all == null) || (index < -1) || (index >= all.getFuel().length) ? 0 : all.getFuel()[index + 1];
    }

    public List<AirshipLicense> licenseRows() {
        WorldPartition.assertOwner();
        final List<AirshipLicense> rows = new ArrayList<>(airShipsInfo.size());
        airShipsInfo.forEach((clanId, info) -> {
            final Clan clan = ClanTable.getInstance().getClan(clanId);
            if (clan != null) {
                rows.add(new AirshipLicense(clan.getPersistentId(), info.getInt("fuel")));
            }
        });
        return rows;
    }

    @StartupPass
    private void loadLicenses() {
        final List<AirshipLicense> stored = airshipRepository.findAll();
        for (AirshipLicense license : stored) {
            final StatSet info = new StatSet();
            info.set("fuel", license.fuel());
            airShipsInfo.put(IdManager.getInstance().handleOf(license.clanId()), info);
        }

        WorldPartition.writeBehind()
                .register(new AirshipLicensesAggregate(
                        AGGREGATE_ID,
                        List.of(AggregatePart.keyed(
                                "airships",
                                stored,
                                this::licenseRows,
                                AirshipLicense::clanId,
                                new TemplatePartWriter<>(template),
                                airshipRepository::findAll))));
        log.info("Loaded {} private airships", airShipsInfo.size());
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static AirShipManager getInstance() {
        WorldPartition.assertOwner();
        final AirShipManager current = instance;
        if (current == null) {
            throw new IllegalStateException("AirShipManager is used before the Spring context created it.");
        }
        return current;
    }
}
