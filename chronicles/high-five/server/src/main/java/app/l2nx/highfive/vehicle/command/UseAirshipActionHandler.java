/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.ReportedBots;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.AirshipAction;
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

        if (!player.isInAirShip()) {
            return;
        }

        final AirShip ship = player.getAirShip();
        switch (action) {
            case TAKE_HELM -> {
                if (ship.setCaptain(player)) {
                    player.broadcastUserInfo();
                }
            }
            case LEAVE_HELM -> leaveHelm(player, ship);
            case SHOW_DESTINATIONS -> AirShipManager.getInstance().sendAirShipTeleportList(player);
            case GET_OFF -> {
                if (ship.isCaptain(player)) {
                    leaveHelm(player, ship);
                } else if (ship.isInDock()) {
                    ship.oustPlayer(player);
                }
            }
        }
    }

    private static void leaveHelm(Player player, AirShip ship) {
        if (ship.isCaptain(player) && ship.setCaptain(null)) {
            player.broadcastUserInfo();
        }
    }
}
