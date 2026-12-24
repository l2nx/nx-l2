/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import org.springframework.stereotype.Component;

@Component
class StopOnBoatHandler implements ContextCommandHandler<Player, StopOnBoat> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, StopOnBoat command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            return;
        }

        if (Vehicle.isOnBoat(player)
                && (Vehicle.of(player).getObjectId() == command.boatHandle())
                && Vehicle.isOnDeck(command.x(), command.y(), command.z())) {
            Vehicle.of(player).setOnDeck(player, new Location(command.x(), command.y(), command.z()));
            player.setHeading(command.heading());
            Replication.emit(player, PassengerStopped.of(player, command.boatHandle()));
        }
    }
}
