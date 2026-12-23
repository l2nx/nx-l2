/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import lombok.Builder;

/** @param succeeded of the piece just tried; {@code true} when the player only looks at the recipe */
@Builder(toBuilder = true)
public record CraftShown(int recipeId, boolean dwarven, int mp, int maxMp, boolean succeeded) implements ViewEvent {
    public static CraftShown of(Player player, RecipeList recipe, boolean succeeded) {
        return builder()
                .recipeId(recipe.getId())
                .dwarven(recipe.isDwarvenRecipe())
                .mp((int) player.getCurrentMp())
                .maxMp(player.getMaxMp())
                .succeeded(succeeded)
                .build();
    }
}
