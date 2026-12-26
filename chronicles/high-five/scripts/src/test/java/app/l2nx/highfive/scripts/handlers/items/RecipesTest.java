/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.items;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.scripts.ScriptText;
import org.junit.jupiter.api.Test;

class RecipesTest {
    private static final int ICARUS_STINGER = 10_382;

    @Test
    void onItemUse_shouldSayThatNobodyKnowsTheRecipe_andUseNothingUp() {
        final Player player = mock(Player.class);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        final Item item = mock(Item.class);
        when(item.getId()).thenReturn(ICARUS_STINGER);
        final RecipeData recipes = mock(RecipeData.class);

        try (var data = mockStatic(RecipeData.class);
                var transfers = mockStatic(ItemTransfers.class)) {
            data.when(RecipeData::getInstance).thenReturn(recipes);

            assertThat(new Recipes().onItemUse(player, item, false)).isFalse();

            transfers.verifyNoInteractions();
        }

        verify(player).tell(ScriptText.RECIPE_UNKNOWN);
    }
}
