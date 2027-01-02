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
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.repository.AirshipLicense;
import app.l2nx.highfive.vehicle.repository.AirshipLicensesAggregate;
import app.l2nx.highfive.vehicle.repository.AirshipRepository;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown.Destination;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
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

    /** In the protocol: of the destination for an airship that only leaves. */
    private static final int FIRST_NUMBER = -1;

    private static AirShipManager instance;

    // Of each clan with a licence; the fuel in the tank is the fuel of the licence.
    private final Int2ObjectMap<Helm> licences = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<Vehicle> airShips = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<DockedAirship> docks = new Int2ObjectLinkedOpenHashMap<>();
    // By dock, until an airship leaves it: one may be put away before it gets there.
    private final Int2ObjectMap<Vehicle> summoned = new Int2ObjectLinkedOpenHashMap<>();
    // Of the airships of clans that are in the world.
    private final Map<Vehicle, ScheduledFuture<?>> watches = new Reference2ObjectOpenHashMap<>();

    private final AirshipRepository airshipRepository;
    private final JdbcAggregateOperations template;

    public AirShipManager(AirshipRepository airshipRepository, JdbcAggregateOperations template) {
        this.airshipRepository = airshipRepository;
        this.template = template;
        instance = this;
    }

    public Vehicle getNewAirShip(int x, int y, int z, int heading) {
        WorldPartition.assertOwner();
        return launch(new Vehicle(VehicleKind.AIRSHIP), x, y, z, heading);
    }

    /** @param clanId has a licence */
    public Vehicle getNewAirShip(int x, int y, int z, int heading, int clanId) {
        WorldPartition.assertOwner();
        final Helm helm = licences.get(clanId);
        if (helm == null) {
            throw new IllegalArgumentException("The clan " + clanId + " has no licence for an airship");
        }

        final Vehicle airship = new Vehicle(VehicleKind.AIRSHIP, helm);
        airShips.put(clanId, airship);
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
                airship,
                WorldPartition.loop().scheduleAtFixedRate(look, FIRST_LOOK_MILLIS, LOOK_MILLIS, TimeUnit.MILLISECONDS));
    }

    private static void burn(Vehicle airship) {
        if (airship.helm().fuel() > 0) {
            Helms.setFuel(airship, airship.helm().fuel() - FUEL_A_MINUTE);
            Helms.tellChanged(airship);
        }
    }

    /** Out of the world for good: the clan summons another one. */
    public void putAway(Vehicle airship) {
        WorldPartition.assertOwner();
        final ScheduledFuture<?> watch = watches.remove(airship);
        if (watch == null) {
            // It is being put away.
            return;
        }

        watch.cancel(false);
        Voyages.end(airship, () -> {
            leaveDock(airship);
            summoned.values().remove(airship);
            airShips.values().remove(airship);
            IdManager.getInstance().releaseId(airship.getObjectId());
            airship.helm().refreshHandle();
            keepSummonPaid(airship.helm(), false);
        });
    }

    public void openDock(AirshipDock dock) {
        WorldPartition.assertOwner();
        docks.put(dock.zoneId(), new DockedAirship(dock, this::putAway));
    }

    /** @return {@code null} while the dock is empty */
    public Vehicle lyingIn(AirshipDock dock) {
        WorldPartition.assertOwner();
        return docks.get(dock.zoneId()).getAirship();
    }

    /** Whether an airship may be summoned to it: not while the last one summoned is on its way or lies there. */
    public boolean isFree(AirshipDock dock) {
        WorldPartition.assertOwner();
        return !summoned.containsKey(dock.zoneId());
    }

    /** The airship of a clan with a licence comes into a free dock. */
    public Vehicle summon(AirshipDock dock, int clanId) {
        WorldPartition.assertOwner();
        final Location at = dock.summonedAt();
        final Vehicle airship = getNewAirShip(at.getX(), at.getY(), at.getZ(), 0, clanId);
        summoned.put(dock.zoneId(), airship);
        Voyages.follow(airship, dock.arrivalWay());
        return airship;
    }

    /** For an airship with a timetable: it lies there until it casts off. */
    public void moor(Vehicle airship, int dockId) {
        WorldPartition.assertOwner();
        airship.setInDock(dockId);
    }

    public void castOff(Vehicle airship) {
        WorldPartition.assertOwner();
        airship.setInDock(0);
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
            final int dockId = airship.getDockId();
            docks.get(dockId).left();
            summoned.remove(dockId);
        }
    }

    private static boolean isIn(int zoneId, Vehicle airship) {
        return ZoneManager.getInstance()
                .getZoneById(zoneId, ScriptZone.class)
                .isInsideZone(airship.getX(), airship.getY(), airship.getZ());
    }

    public boolean hasAirShipLicense(int ownerId) {
        WorldPartition.assertOwner();
        return licences.containsKey(ownerId);
    }

    /** One move: the clan has the licence in the commit that takes its price. */
    public boolean buyLicense(Player leader, ItemHolder price, Npc seller) {
        WorldPartition.assertOwner();
        return WorldPartition.writeBehind().move(() -> {
            if (!Items.chargeAll(ItemProcessType.FEE, leader, List.of(price), seller)) {
                return false;
            }
            registerLicense(leader.getClanId());
            return true;
        });
    }

    /** Commits with the licence the move takes for it. */
    public void registerLicense(int ownerId) {
        WorldPartition.assertOwner();
        if (licences.containsKey(ownerId)) {
            return;
        }

        grant(ownerId, Helm.MAX_FUEL, false);
        WorldPartition.writeBehind().join(AGGREGATE_ID);
    }

    /**
     * One move: the summon is paid in the commit that takes its price. Nothing is taken when the last airship the clan
     * has paid for was lost with the server.
     */
    public boolean paySummon(Player player, ItemHolder price, Npc controller) {
        WorldPartition.assertOwner();
        final Helm helm = licences.get(player.getClanId());
        return helm.isSummonPaid()
                || WorldPartition.writeBehind().move(() -> {
                    if (!Items.chargeAll(ItemProcessType.FEE, player, List.of(price), controller)) {
                        return false;
                    }
                    keepSummonPaid(helm, true);
                    return true;
                });
    }

    private static void keepSummonPaid(Helm helm, boolean paid) {
        WorldPartition.writeBehind().move(() -> {
            helm.setSummonPaid(paid);
            WorldPartition.writeBehind().join(AGGREGATE_ID);
        });
    }

    /**
     * Drops the license and the airship of a dissolved clan; a new clan may get the same handle.
     */
    public void releaseClan(int clanId) {
        WorldPartition.assertOwner();
        licences.remove(clanId);
        airShips.remove(clanId);
    }

    public boolean hasAirShip(int ownerId) {
        WorldPartition.assertOwner();
        final Vehicle ship = airShips.get(ownerId);
        return (ship != null) && ship.isSpawned();
    }

    public void sendAirShipTeleportList(Player player) {
        WorldPartition.assertOwner();
        final Vehicle ship = Vehicle.of(player);
        if (!Helm.isHeldBy(player) || !ship.isInDock() || ship.isMoving()) {
            return;
        }

        final AirshipDock dock = docks.get(ship.getDockId()).getDock();
        final List<Destination> shown = new ArrayList<>(dock.destinations().size());
        for (AirshipDock.Destination destination : dock.destinations()) {
            shown.add(Destination.builder()
                    .number(shown.size() + FIRST_NUMBER)
                    .fuel(destination.fuel())
                    .x(destination.goal().getX())
                    .y(destination.goal().getY())
                    .z(destination.goal().getZ())
                    .build());
        }
        player.tell(new AirshipDestinationsShown(dock.mapId(), shown));
    }

    /** @param number as shown to the captain */
    public Optional<AirshipDock.Destination> destination(int dockId, int number) {
        WorldPartition.assertOwner();
        final List<AirshipDock.Destination> all = docks.get(dockId).getDock().destinations();
        final int index = number - FIRST_NUMBER;
        return (index < 0) || (index >= all.size()) ? Optional.empty() : Optional.of(all.get(index));
    }

    public VehiclePathPoint[] wayTo(int dockId, AirshipDock.Destination destination) {
        WorldPartition.assertOwner();
        return docks.get(dockId).getDock().wayTo(destination);
    }

    public List<AirshipLicense> licenseRows() {
        WorldPartition.assertOwner();
        final List<AirshipLicense> rows = new ArrayList<>(licences.size());
        licences.forEach((clanId, helm) -> {
            final Clan clan = ClanTable.getInstance().getClan(clanId);
            if (clan != null) {
                rows.add(new AirshipLicense(clan.getPersistentId(), helm.fuel(), helm.isSummonPaid()));
            }
        });
        return rows;
    }

    private void grant(int clanId, int fuel, boolean summonPaid) {
        final Helm helm = new Helm(clanId);
        helm.setFuel(fuel);
        helm.setSummonPaid(summonPaid);
        licences.put(clanId, helm);
    }

    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<AirshipLicense> stored = airshipRepository.findAll();
        for (AirshipLicense license : stored) {
            grant(IdManager.getInstance().handleOf(license.clanId()), license.fuel(), license.summonPaid());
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
        log.info("Loaded {} private airships", licences.size());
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
