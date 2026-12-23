/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.recipe.RecipeBooks;
import java.util.List;

/** The recipes of a player, the dwarven or the common ones. */
public record RecipeBookShown(boolean dwarven, int maxMp, List<Integer> recipeIds) implements ViewEvent {
    public RecipeBookShown {
        recipeIds = List.copyOf(recipeIds);
    }

    public static RecipeBookShown of(Player player, boolean dwarven) {
        return new RecipeBookShown(
                dwarven,
                player.getMaxMp(),
                (dwarven ? RecipeBooks.dwarvenOf(player) : RecipeBooks.commonOf(player))
                        .stream().map(RecipeList::getId).toList());
    }
}
