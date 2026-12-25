/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.repository.CharacterRecipeShopItem;
import app.l2nx.highfive.recipe.repository.CharacterRecipeShopRepository;
import app.l2nx.highfive.recipe.repository.WorkshopTable;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.CRAFTING")
class WorkshopsTest {
    private static final UUID CHARACTER_ID = UUID.fromString("00000000-0000-7000-8000-000000000001");

    private final CharacterRecipeShopRepository stored = mock(CharacterRecipeShopRepository.class);
    private final WorkshopTable table = new WorkshopTable(stored);
    private final Player player = WorldTestObjects.player(1);
    private final ChangedSetting<CraftingSettings> settings = ChangedSetting.of(GameSettings.CRAFTING);

    @AfterEach
    void restore() {
        settings.close();
    }

    private static CharacterRecipeShopItem row(int recipeId, long price, int sortOrder) {
        return CharacterRecipeShopItem.builder()
                .id(new CharacterRecipeShopItem.Key(CHARACTER_ID, recipeId))
                .price(price)
                .sortOrder(sortOrder)
                .build();
    }

    /** Loads the rows on a server that keeps the offers or does not, and does the rest in the same pass. */
    private List<CharacterRecipeShopItem> rowsAfter(boolean offersKept, Runnable rest) {
        settings.to("offers-kept=" + offersKept);
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
        when(stored.findAllByCharacterIds(List.of(CHARACTER_ID))).thenReturn(List.of(row(10, 100, 1), row(11, 200, 2)));
        return WorldLoopExtension.callInPass(() -> {
            new Workshops(table).loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
            rest.run();
            return table.rows(player);
        });
    }

    @Nested
    class SetOffers {
        @Test
        void setOffers_shouldKeepTheirOrderInTheRows() {
            final List<CharacterRecipeShopItem> actual = rowsAfter(
                    true,
                    () -> Workshops.setOffers(player, List.of(new WorkshopOffer(12, 300), new WorkshopOffer(10, 100))));

            assertThat(actual).containsExactly(row(12, 300, 1), row(10, 100, 2));
        }

        @Test
        void setOffers_shouldKeepTheLastPrice_whenTheClientNamesARecipeTwice() {
            final List<CharacterRecipeShopItem> actual = rowsAfter(
                    true,
                    () -> Workshops.setOffers(player, List.of(new WorkshopOffer(10, 100), new WorkshopOffer(10, 500))));

            assertThat(actual).containsExactly(row(10, 500, 1));
        }

        @Test
        void setOffers_shouldWriteNoRows_whenTheServerDoesNotKeepThem() {
            final List<CharacterRecipeShopItem> actual =
                    rowsAfter(false, () -> Workshops.setOffers(player, List.of(new WorkshopOffer(12, 300))));

            assertThat(actual).isEmpty();
        }
    }

    @Nested
    class SetTitle {
        @Test
        void setTitle_shouldLeaveTheOffers() {
            final List<CharacterRecipeShopItem> actual =
                    rowsAfter(true, () -> Workshops.setTitle(player, "Cheap swords"));

            assertThat(actual).containsExactly(row(10, 100, 1), row(11, 200, 2));
            assertThat(WorldLoopExtension.callInPass(() -> Workshops.titleOf(player)))
                    .isEqualTo("Cheap swords");
        }
    }

    @Nested
    class DropOffersNotShown {
        @Test
        void dropOffersNotShown_shouldDropTheOtherKind_andWhatThePlayerHasForgotten() {
            final RecipeList dwarven = mock(RecipeList.class);
            when(dwarven.getId()).thenReturn(11);
            final RecipeData recipes = mock(RecipeData.class);
            when(recipes.getRecipeList(11)).thenReturn(dwarven);

            final List<CharacterRecipeShopItem> actual = rowsAfter(true, () -> {
                RecipeBook.KEY.attach(player, new RecipeBook(List.of(10), Map.of(0, List.of(11))));
                Workshops.setOffers(
                        player,
                        List.of(new WorkshopOffer(10, 100), new WorkshopOffer(11, 200), new WorkshopOffer(12, 300)));
                try (MockedStatic<RecipeData> data = mockStatic(RecipeData.class)) {
                    data.when(RecipeData::getInstance).thenReturn(recipes);
                    Workshops.dropOffersNotShown(player, true);
                }
            });

            assertThat(actual).containsExactly(row(11, 200, 1));
        }
    }
}
