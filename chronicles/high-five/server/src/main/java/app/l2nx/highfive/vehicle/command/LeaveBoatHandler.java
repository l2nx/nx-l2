/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.VehicleKind;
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
        if (!player.isInBoat()
                || (player.getBoat().getObjectId() != command.boatHandle())
                || player.getBoat().isMoving()
                || !player.isInsideRadius3D(x, y, z, 1000)
                || !player.getBoat().isNear(x, y, z)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        Vehicle.endWalkOnDeck(player);
        Replication.emit(player, PassengerStopped.of(player, command.boatHandle()));
        player.setVehicle(null);
        player.setInVehiclePosition(null);
        player.tell(ActionCancelled.INSTANCE);
        Replication.emit(
                player,
                WentAshore.builder()
                        .handle(player.getObjectId())
                        .vehicleHandle(command.boatHandle())
                        .kind(VehicleKind.BOAT)
                        .x(x)
                        .y(y)
                        .z(z)
                        .build());
        final GeoPoint ashore = Routes.ashore(new GeoPoint(x, y, z));
        player.setXYZ(ashore.x(), ashore.y(), ashore.z());
        player.revalidateZone(true);
    }
}
