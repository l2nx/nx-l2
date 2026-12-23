/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.Crafts;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class CraftItemHandler implements ContextCommandHandler<Player, CraftItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, CraftItem command) {
        if (player.getClient().getFloodProtectors().canManufacture()) {
            Crafts.craft(player, command.recipeId());
        }
    }
}
