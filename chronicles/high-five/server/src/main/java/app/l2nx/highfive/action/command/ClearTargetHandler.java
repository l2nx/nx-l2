/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ClearTargetHandler implements ContextCommandHandler<Player, ClearTarget> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ClearTarget command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TARGET_CANCEL)) {
            return;
        }

        if (player.isLockedTarget()) {
            player.getPort().emit(MessageShown.of(MessageKey.TARGET_LOCKED));
            return;
        }

        if (command.abortCastFirst() && player.isCastingNow() && player.canAbortCast()) {
            player.abortCast();
        } else if (player.getTarget() != null) {
            player.setTarget(null);
        } else if (!command.abortCastFirst() && Vehicle.isOnAirship(player)) {
            // The helm is a target of the client alone.
            Replication.emit(player, TargetCleared.of(player));
        }
    }
}
