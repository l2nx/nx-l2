/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.Crafts;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class OrderCraftHandler implements ContextCommandHandler<Player, OrderCraft> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, OrderCraft command) {
        final Player master = World.getPlayer(command.masterHandle());
        if (master == null) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (player.getClient().getFloodProtectors().canManufacture()) {
            Crafts.craftFor(player, master, new WorkshopOffer(command.recipeId(), command.price()));
        }
    }
}
