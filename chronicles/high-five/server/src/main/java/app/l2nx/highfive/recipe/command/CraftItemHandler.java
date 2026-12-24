/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.CraftOrders;
import app.l2nx.highfive.recipe.Crafts;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.model.CraftOrder;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class CraftItemHandler implements ContextCommandHandler<Player, CraftItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, CraftItem command) {
        if (command.repeats()) {
            CraftOrders.add(player, new CraftOrder(CraftOrder.NO_MASTER, new WorkshopOffer(command.recipeId(), 0)));
        } else if (player.getClient().getFloodProtectors().admits(PacketLimit.CRAFT)
                && Crafts.craft(player, command.recipeId())) {
            player.getInventory().show(false);
        }
    }
}
