/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.ReportedBots;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.AirshipAction;
import app.l2nx.highfive.vehicle.Helms;
import app.l2nx.highfive.vehicle.Passengers;
import org.springframework.stereotype.Component;

@Component
class UseAirshipActionHandler implements ContextCommandHandler<Player, UseAirshipAction> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, UseAirshipAction command) {
        final AirshipAction action = command.action();
        // Only the last button is shown to a transformed player.
        if (player.isAlikeDead()
                || player.isOutOfControl()
                || (player.isTransformed() && (action != AirshipAction.GET_OFF))) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (ReportedBots.mayNot(player, action.getNumber())) {
            player.tell(MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!Vehicle.isOnAirship(player)) {
            return;
        }

        switch (action) {
            case TAKE_HELM -> Helms.take(Vehicle.of(player), player);
            case LEAVE_HELM -> leaveHelm(player);
            case SHOW_DESTINATIONS -> AirShipManager.getInstance().sendAirShipTeleportList(player);
            case GET_OFF -> {
                if (Helm.isHeldBy(player)) {
                    leaveHelm(player);
                } else if (Vehicle.of(player).isInDock() && !Vehicle.of(player).waitsForPassengers()) {
                    Passengers.putAshore(player);
                }
            }
        }
    }

    private static void leaveHelm(Player player) {
        if (Helm.isHeldBy(player)) {
            Helms.leave(player);
            player.broadcastUserInfo();
        }
    }
}
