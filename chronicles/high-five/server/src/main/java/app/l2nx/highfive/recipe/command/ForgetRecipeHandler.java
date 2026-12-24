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
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.recipe.view.RecipeBookShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class ForgetRecipeHandler implements ContextCommandHandler<Player, ForgetRecipe> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ForgetRecipe command) {
        final RecipeList recipe = RecipeData.getInstance().getRecipeList(command.recipeId());
        if ((recipe == null) || !player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        RecipeBooks.forget(player, recipe.getId());
        player.tell(RecipeBookShown.of(player, recipe.isDwarvenRecipe()));
    }
}
