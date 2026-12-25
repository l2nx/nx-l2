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
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.Passengers;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import app.l2nx.highfive.vehicle.view.WentAshore;
import org.springframework.stereotype.Component;

@Component
class LeaveBoatHandler implements ContextCommandHandler<Player, LeaveBoat> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, LeaveBoat command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final int x = command.x();
        final int y = command.y();
        final int z = command.z();
        if (!Vehicle.isOnBoat(player)
                || (Vehicle.of(player).getObjectId() != command.boatHandle())
                || Vehicle.of(player).isMoving()
                || !player.isInsideRadius3D(x, y, z, 1000)
                || !Vehicle.of(player).isNear(x, y, z)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final Location goal = player.isMoving()
                ? new Location(player.getXdestination(), player.getYdestination(), player.getZdestination())
                : null;
        Vehicle.endWalkOnDeck(player);
        Replication.emit(player, PassengerStopped.of(player, command.boatHandle()));
        final WentAshore ashoreNow = WentAshore.of(player, Vehicle.of(player), new Location(x, y, z));
        Passengers.takeOff(player);
        player.tell(ActionCancelled.INSTANCE);
        Replication.emit(player, ashoreNow);
        final GeoPoint ashore = Routes.ashore(new GeoPoint(x, y, z));
        player.setXYZ(ashore.x(), ashore.y(), ashore.z());
        player.revalidateZone(true);
        // Not after a jump into the water.
        if ((goal != null) && (Geo.height(ashore.x(), ashore.y(), ashore.z()) == ashore.z())) {
            // Its client steps back on board when it is told a way from the rim: first it has to stand on the pier.
            player.tell(PositionCorrected.of(player));
            player.getAI().setIntentionMoveTo(goal);
        }
    }
}
