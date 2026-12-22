/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class CompleteTeleportHandler implements ContextCommandHandler<Player, CompleteTeleport> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, CompleteTeleport command) {
        // Unasked it would give the protection of an arrival at any moment.
        if (player.isTeleporting()) {
            final int x = player.getX();
            final int y = player.getY();
            final int z = player.getZ();
            MassWork.run(Kind.PLAYER, () -> {
                // Sent on elsewhere meanwhile, its client will answer for the new place.
                final boolean stillThere = player.getX() == x && player.getY() == y && player.getZ() == z;
                if (stillThere && player.isOnline() && player.isTeleporting()) {
                    player.onTeleported();
                }
            });
        }
        player.updateUserInfo();
    }
}
