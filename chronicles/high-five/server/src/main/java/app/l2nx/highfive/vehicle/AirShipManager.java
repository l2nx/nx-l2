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
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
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
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@SingleWriter
public class AirShipManager {
    private static final UUID AGGREGATE_ID = AggregateIds.named(AirshipLicensesAggregate.TYPE);

    private static final int SPEED = 280;
    private static final int ROTATION_SPEED = 2_000;
    private static final int FUEL_A_MINUTE = 10;

    /** When an airship may be found without passengers for the first time, and then again. */
    private static final int FIRST_LOOK_MILLIS = 60_000;

    private static final int LOOK_MILLIS = 10_000;
    private static final int LOOKS_A_MINUTE = 6;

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

    private final Int2ObjectMap<StatSet> airShipsInfo = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<Vehicle> airShips = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<DockKeeper> docks = new Int2ObjectLinkedOpenHashMap<>();
    // Of the airship of each clan that is in the world.
    private final Int2ObjectMap<ScheduledFuture<?>> watches = new Int2ObjectLinkedOpenHashMap<>();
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
        loadLicenses();
    }

    public Vehicle getNewAirShip(int x, int y, int z, int heading) {
        WorldPartition.assertOwner();
        return launch(new Vehicle(VehicleKind.AIRSHIP), x, y, z, heading);
    }

    /** @return {@code null} for a clan without a licence */
    public Vehicle getNewAirShip(int x, int y, int z, int heading, int clanId) {
        WorldPartition.assertOwner();
        final StatSet info = airShipsInfo.get(clanId);
        if (info == null) {
            return null;
        }

        Vehicle airship = airShips.get(clanId);
        if (airship != null) {
            airship.refreshId();
        } else {
            airship = new Vehicle(VehicleKind.AIRSHIP, new Helm(clanId));
            airship.helm().setFuel(info.getInt("fuel"));
            airShips.put(clanId, airship);
        }

        launch(airship, x, y, z, heading);
        lookForDock(airship);
        watch(airship);
        return airship;
    }

    private static Vehicle launch(Vehicle airship, int x, int y, int z, int heading) {
        airship.setSpeeds(SPEED, ROTATION_SPEED);
        airship.setHeading(heading);
        airship.spawnMe(x, y, z);
        return airship;
    }

    private void watch(Vehicle airship) {
        final int clanId = airship.helm().clanId();
        final Runnable look = new Runnable() {
            private int looks;

            @Override
            public void run() {
                if (airship.isEmpty() && !airship.isInDock()) {
                    putAway(airship);
                } else if ((looks++ % LOOKS_A_MINUTE) == 0) {
                    burn(airship);
                }
            }
        };
        watches.put(
                clanId,
                WorldPartition.loop().scheduleAtFixedRate(look, FIRST_LOOK_MILLIS, LOOK_MILLIS, TimeUnit.MILLISECONDS));
    }

    private static void burn(Vehicle airship) {
        if (airship.helm().fuel() > 0) {
            Helms.setFuel(airship, airship.helm().fuel() - FUEL_A_MINUTE);
            Helms.tellChanged(airship);
        }
    }

    /** Out of the world, until the clan summons it again. */
    public void putAway(Vehicle airship) {
        WorldPartition.assertOwner();
        final int clanId = airship.helm().clanId();
        final ScheduledFuture<?> watch = watches.remove(clanId);
        if (watch == null) {
            // It is being put away.
            return;
        }

        watch.cancel(false);
        Voyages.end(airship, () -> {
            leaveDock(airship);
            final StatSet info = airShipsInfo.get(clanId);
            if (info != null) {
                info.set("fuel", airship.helm().fuel());
            }
        });
    }

    /** @param zoneId a {@code ScriptZone}: an airship lies in the dock while it is inside */
    public void registerDock(int zoneId, DockKeeper keeper) {
        WorldPartition.assertOwner();
        docks.put(zoneId, keeper);
    }

    /** At every step of the airship of a clan. */
    void lookForDock(Vehicle airship) {
        if (airship.isInDock() && !isIn(airship.getDockId(), airship)) {
            leaveDock(airship);
        }
        if (!airship.isInDock()) {
            docks.int2ObjectEntrySet().forEach(dock -> {
                if (isIn(dock.getIntKey(), airship)) {
                    dock.getValue().arrived(airship);
                }
            });
        }
    }

    private void leaveDock(Vehicle airship) {
        if (airship.isInDock()) {
            docks.get(airship.getDockId()).left(airship);
        }
    }

    private static boolean isIn(int zoneId, Vehicle airship) {
        return ZoneManager.getInstance()
                .getZoneById(zoneId, ScriptZone.class)
                .isInsideZone(airship.getX(), airship.getY(), airship.getZ());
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
        final Vehicle ship = airShips.get(ownerId);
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
        if ((player == null) || !Vehicle.isOnAirship(player)) {
            return;
        }

        final Vehicle ship = Vehicle.of(player);
        if (!Helm.isHeldBy(player) || !ship.isInDock() || ship.isMoving()) {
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
