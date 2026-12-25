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

import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.Movies;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** What lies in a dock of the airships of clans: one at a time. */
@RequiredArgsConstructor
final class DockedAirship {
    private static final int EMPTY_STAYS_MILLIS = 300_000;
    private static final int LANDING_MILLIS = 1_000;

    @Getter
    private final AirshipDock dock;

    private final Consumer<Vehicle> putAway;

    // null while the dock is empty.
    @Getter
    private Vehicle airship;

    private ScheduledFuture<?> departure;

    /** At every step of an airship in the zone, until it lies in the dock. */
    void arrived(Vehicle arrived) {
        if (airship != null) {
            return;
        }

        airship = arrived;
        airship.setInDock(dock.zoneId());
        airship.setOustLoc(dock.ashore());
        if (airship.isEmpty()) {
            departure = WorldPartition.loop().schedule(this::sendAway, EMPTY_STAYS_MILLIS, TimeUnit.MILLISECONDS);
            return;
        }

        airship.getPassengers().forEach(passenger -> Movies.play(passenger, dock.landing()));
        WorldPartition.loop()
                .schedule(
                        () -> {
                            if (airship == arrived) {
                                putAway.accept(arrived);
                            }
                        },
                        LANDING_MILLIS,
                        TimeUnit.MILLISECONDS);
    }

    /** Under way, by a teleport, or out of the world. */
    void left() {
        if (departure != null) {
            departure.cancel(false);
            departure = null;
        }
        airship.setInDock(0);
        airship = null;
    }

    private void sendAway() {
        if (!airship.isMoving()) {
            Voyages.follow(airship, dock.departureWay());
        }
    }
}
