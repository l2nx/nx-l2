/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ShowInventoryHandler implements ContextCommandHandler<Player, ShowInventory> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowInventory command) {
        if (player.isInventoryDisabled()
                || !player.getClient().getFloodProtectors().admits(PacketLimit.INVENTORY)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        player.getInventory().show(true);
    }
}
