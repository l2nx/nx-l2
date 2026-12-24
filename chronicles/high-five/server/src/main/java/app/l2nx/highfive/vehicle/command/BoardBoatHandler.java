/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.WaysOnBoard;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.Boarding;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import org.springframework.stereotype.Component;

@Component
class BoardBoatHandler implements ContextCommandHandler<Player, BoardBoat> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, BoardBoat command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final Vehicle boat = BoatManager.getInstance().getBoat(command.boatHandle());
        if ((boat == null)
                || (Vehicle.isAboard(player) && !boat.carries(player))
                || !Boarding.admits(boat, player)
                || !Vehicle.isOnDeck(command.x(), command.y(), command.z())) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        WaysOnBoard.end(player);
        boat.setOnDeck(player, new Location(command.x(), command.y(), command.z()));
        Replication.emit(player, PassengerBoarded.of(player, boat));
        player.setXYZ(boat.getX(), boat.getY(), boat.getZ());
        player.revalidateZone(true);
    }
}
