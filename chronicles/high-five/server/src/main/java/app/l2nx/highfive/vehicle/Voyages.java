/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.vehicle;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.vehicle.view.BoatStarted;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * How ships sail: straight from point to point, over no ground and around no obstacle. The place follows from the game
 * time. A pass that comes late puts the ship where it has to be by then, and still carries out every point in between, in
 * order and once.
 */
public final class Voyages {
    static final int STEP_MILLIS = 100;

    /** What a timetable waits for after the end of a way. */
    private static final int TIMETABLE_DELAY_MILLIS = 10;

    private Voyages() {}

    /** @param timetable called at the end of every way, and when it has asked for it */
    public static void keepTimetable(Vehicle vehicle, Runnable timetable) {
        WorldPartition.assertOwner();
        vehicle.voyage().keep(timetable);
    }

    public static void keepTimetable(Vehicle vehicle, List<TimetableStep> steps, Duration beforeTheFirst) {
        keepTimetable(vehicle, new Timetable(vehicle, steps));
        callTimetable(vehicle, (int) beforeTheFirst.toMillis());
    }

    /** Calls the timetable of the vehicle later, unless it keeps another one by then or none. */
    public static void callTimetable(Vehicle vehicle, int delayMillis) {
        WorldPartition.assertOwner();
        final Runnable called = vehicle.voyage().timetable();
        if (called != null) {
            WorldPartition.loop()
                    .schedule(
                            () -> {
                                if (vehicle.voyage().timetable() == called) {
                                    called.run();
                                }
                            },
                            delayMillis,
                            TimeUnit.MILLISECONDS);
        }
    }

    /** Sends the vehicle along the points, whatever it was doing. */
    public static void follow(Vehicle vehicle, VehiclePathPoint... way) {
        WorldPartition.assertOwner();
        if (vehicle.waitsForPassengers()) {
            // Behind the last of them.
            MassWork.run(Kind.CROWD, () -> follow(vehicle, way));
            return;
        }

        final Voyage voyage = vehicle.voyage();
        if (vehicle.isBoat() && !voyage.isUnderWay()) {
            Replication.emit(vehicle, new BoatStarted(vehicle.getObjectId()));
        }
        voyage.end();
        voyage.follow(way);
        goOn(vehicle, WorldPartition.loop().gameNow());
    }

    /** Sends the vehicle to one place, at the speed it has. */
    public static void steer(Vehicle vehicle, int x, int y, int z) {
        WorldPartition.assertOwner();
        vehicle.voyage().end();
        sail(vehicle, new GeoPoint(x, y, z), WorldPartition.loop().gameNow());
    }

    public static void stop(Vehicle vehicle) {
        WorldPartition.assertOwner();
        if (vehicle.voyage().isUnderWay()) {
            vehicle.voyage().end();
            Replication.emit(vehicle, VehicleStopped.of(vehicle));
        }
    }

    /**
     * Takes the vehicle out of the world when everybody on board has been put ashore.
     *
     * @param then when it is gone
     */
    public static void end(Vehicle vehicle, Runnable then) {
        WorldPartition.assertOwner();
        vehicle.voyage().keep(null);
        stop(vehicle);
        Passengers.putAllAshore(vehicle, () -> {
            vehicle.decayMe();
            vehicle.setWorldRegion(null);
            then.run();
        });
    }

    private static void step(Vehicle vehicle) {
        final Voyage voyage = vehicle.voyage();
        final long now = WorldPartition.loop().gameNow();
        keepSpeed(vehicle);
        for (Leg leg = voyage.leg(); (leg != null) && (leg.endsAt() <= now); leg = voyage.leg()) {
            carryTo(vehicle, leg.to());
            // A dock it has come into may have sent it on, or away.
            if (voyage.leg() == leg) {
                goOn(vehicle, leg.endsAt());
            }
        }
        // A leg that begins now has its ship at its start already.
        if (voyage.isUnderWay() && (voyage.leg().startedAt() < now)) {
            voyage.stepped(now);
            carryTo(vehicle, voyage.leg().at(now));
        }
    }

    private static void carryTo(Vehicle vehicle, GeoPoint place) {
        vehicle.carryTo(place);
        lookForDock(vehicle);
    }

    private static void lookForDock(Vehicle vehicle) {
        if (vehicle.helm() != null) {
            AirShipManager.getInstance().lookForDock(vehicle);
        }
    }

    /** An airship without fuel crawls from where it is. */
    private static void keepSpeed(Vehicle vehicle) {
        final Voyage voyage = vehicle.voyage();
        final double speed = vehicle.speed();
        if (voyage.leg().speed() != speed) {
            voyage.sail(Leg.of(placeOf(vehicle), voyage.leg().to(), speed, voyage.steppedAt()));
        }
    }

    /** @param since when it came to the last point, which a late pass learns afterwards */
    private static void goOn(Vehicle vehicle, long since) {
        final VehiclePathPoint point = vehicle.voyage().nextPoint();
        if ((point != null) && (point.getMoveSpeed() != 0)) {
            vehicle.setSpeeds(point.getMoveSpeed(), point.getRotationSpeed());
            sail(vehicle, new GeoPoint(point.getX(), point.getY(), point.getZ()), since);
            return;
        }

        vehicle.voyage().end();
        if (point != null) {
            // Without a speed it is a teleport, and the other number the heading.
            teleport(vehicle, new Location(point.getX(), point.getY(), point.getZ(), point.getRotationSpeed()));
            return;
        }
        callTimetable(vehicle, TIMETABLE_DELAY_MILLIS);
    }

    private static void teleport(Vehicle vehicle, Location goal) {
        Passengers.eachInTurn(vehicle, passenger -> {
            // For this call alone: whoever is sent elsewhere meanwhile is off the ship.
            vehicle.setTeleporting(true);
            try {
                passenger.teleToLocation(goal, false);
            } finally {
                vehicle.setTeleporting(false);
            }
        });
        vehicle.decayMe();
        if (goal.getHeading() != 0) {
            vehicle.setHeading(goal.getHeading());
        }
        vehicle.spawnMe(goal.getX(), goal.getY(), goal.getZ());
        Passengers.afterAll(vehicle, () -> {
            lookForDock(vehicle);
            callTimetable(vehicle, TIMETABLE_DELAY_MILLIS);
        });
    }

    private static void sail(Vehicle vehicle, GeoPoint goal, long since) {
        final Voyage voyage = vehicle.voyage();
        final GeoPoint from = placeOf(vehicle);
        if (Math.hypot((double) goal.x() - from.x(), (double) goal.y() - from.y()) > 1) {
            vehicle.setHeading(LocationUtil.calculateHeadingFrom(from.x(), from.y(), goal.x(), goal.y()));
        }
        voyage.sail(Leg.of(from, goal, vehicle.speed(), since));
        if (!voyage.isStepping()) {
            voyage.step(WorldPartition.loop()
                    .scheduleAtFixedRate(() -> step(vehicle), STEP_MILLIS, STEP_MILLIS, TimeUnit.MILLISECONDS));
        }
        Replication.emit(vehicle, VehicleSailed.of(vehicle));
    }

    private static GeoPoint placeOf(Vehicle vehicle) {
        return new GeoPoint(vehicle.getX(), vehicle.getY(), vehicle.getZ());
    }
}
