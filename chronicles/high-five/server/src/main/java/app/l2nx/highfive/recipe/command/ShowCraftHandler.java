/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.recipe.view.CraftShown;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class ShowCraftHandler implements ContextCommandHandler<Player, ShowCraft> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowCraft command) {
        final RecipeList recipe = RecipeData.getInstance().getRecipeList(command.recipeId());
        player.tell(recipe == null ? ActionCancelled.INSTANCE : CraftShown.of(player, recipe, true));
    }
}
