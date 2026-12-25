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
package app.l2nx.highfive.scripts.vehicles;

import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.SoundPlayedAt;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.FerryDock;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.TimetableStep;
import app.l2nx.highfive.vehicle.VehiclePathPoint;
import app.l2nx.highfive.vehicle.Voyages;
import java.time.Duration;
import lombok.RequiredArgsConstructor;

/** What the ferries of one line do. All they announce is heard at both of its docks. */
@RequiredArgsConstructor
final class FerryLine {
    private static final String BELL = "itemsound.ship_arrival_departure";
    private static final Duration BEFORE_THE_NEXT_TRY = Duration.ofSeconds(5);
    private static final int TRIES_FOR_ONE_ANNOUNCEMENT = 36;

    enum Bell {
        /** Heard by those who see the ferry. */
        ON_THE_FERRY,
        /** Heard at both docks. */
        AT_THE_DOCKS
    }

    private final BoatManager boats;
    private final FerryDock home;
    private final FerryDock away;
    private final Bell bell;

    TimetableStep announce(MessageKey... lines) {
        return (_, _) -> {
            tell(lines);
            return true;
        };
    }

    /** @param ticket 0 for a free ride */
    TimetableStep depart(FerryDock from, int ticket, VehiclePathPoint[] way, MessageKey... lines) {
        return (ferry, _) -> {
            boats.releaseDock(ferry);
            tell(lines);
            ring(ferry, from);
            Passengers.takeFares(ferry, ticket, from.getPier(), () -> Voyages.follow(ferry, way));
            return true;
        };
    }

    /** Waits as long as another ferry lies there. */
    TimetableStep comeIn(FerryDock to, int speed, int rotationSpeed, MessageKey delayed) {
        final VehiclePathPoint berth = new VehiclePathPoint(
                to.getBerth().getX(), to.getBerth().getY(), to.getBerth().getZ(), speed, rotationSpeed);
        return (ferry, refused) -> {
            if (!boats.isHeld(to)) {
                Voyages.follow(ferry, berth);
                return true;
            }
            if ((refused % TRIES_FOR_ONE_ANNOUNCEMENT) == 0) {
                tell(delayed);
            }
            Voyages.callTimetable(ferry, (int) BEFORE_THE_NEXT_TRY.toMillis());
            return false;
        };
    }

    TimetableStep arrive(FerryDock at, MessageKey... lines) {
        return (ferry, _) -> {
            boats.holdDock(ferry, at);
            tell(lines);
            ring(ferry, at);
            return true;
        };
    }

    private void tell(MessageKey... lines) {
        boats.announce(home.getBerth(), away.getBerth(), lines);
    }

    private void ring(Vehicle ferry, FerryDock dock) {
        final SoundPlayedAt sound = SoundPlayedAt.effectFrom(ferry, dock.getBerth(), BELL);
        switch (bell) {
            case ON_THE_FERRY -> Replication.emit(ferry, sound);
            case AT_THE_DOCKS -> boats.tell(home.getBerth(), away.getBerth(), sound);
        }
    }
}
