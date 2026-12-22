/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.actor.holders.player.Shortcut;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.recipe.repository.CharacterRecipe;
import app.l2nx.highfive.recipe.repository.CharacterRecipeRepository;
import app.l2nx.highfive.recipe.repository.RecipeBookTable;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RecipeBooksTest {
    private static final UUID CHARACTER_ID = UUID.fromString("00000000-0000-7000-8000-000000000001");

    private final CharacterRecipeRepository stored = mock(CharacterRecipeRepository.class);
    private final RecipeBookTable table = new RecipeBookTable(stored);
    private final Player player = WorldTestObjects.player(1);

    private static CharacterRecipe row(int classIndex, int recipeId, boolean dwarven) {
        return CharacterRecipe.builder()
                .id(new CharacterRecipe.Key(CHARACTER_ID, classIndex, recipeId))
                .dwarven(dwarven)
                .build();
    }

    private static RecipeList recipe(int id, boolean dwarven) {
        final RecipeList recipe = mock(RecipeList.class);
        when(recipe.getId()).thenReturn(id);
        when(recipe.isDwarvenRecipe()).thenReturn(dwarven);
        return recipe;
    }

    /** Loads the rows and does the rest in the same pass. */
    private void with(List<CharacterRecipe> rows, Runnable rest) {
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
        when(stored.findAllByCharacterId(CHARACTER_ID)).thenReturn(rows);
        WorldLoopExtension.runInPass(() -> {
            new RecipeBooks(table).loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
            rest.run();
        });
    }

    private List<CharacterRecipe> rowsNow() {
        return WorldLoopExtension.callInPass(() -> table.rows(player));
    }

    private boolean holds(int recipeId) {
        return WorldLoopExtension.callInPass(() -> RecipeBooks.holds(player, recipeId));
    }

    @Nested
    class Holds {
        @Test
        void holds_shouldKnowADwarvenRecipe_onlyInTheClassThatLearnedIt() {
            with(List.of(row(0, 10, false), row(1, 11, true)), () -> {});

            assertThat(holds(10)).as("common").isTrue();
            assertThat(holds(11)).as("dwarven of another class").isFalse();
            when(player.getClassIndex()).thenReturn(1);

            assertThat(holds(10)).as("common in the other class").isTrue();
            assertThat(holds(11)).as("dwarven of the class").isTrue();
        }
    }

    @Nested
    class CanCraft {
        @ParameterizedTest(name = "held {0}, dwarven {1}, skill {2}: {3}")
        @CsvSource({"true, true, 3, true", "true, true, 2, false", "true, false, 0, false", "false, true, 3, false"})
        void canCraft_shouldNeedTheRecipeAndTheSkillOfItsKind(
                boolean held, boolean dwarven, int skillLevel, boolean expected) {
            final RecipeList recipe = recipe(10, dwarven);
            when(recipe.getLevel()).thenReturn(3);
            final RecipeData recipes = mock(RecipeData.class);
            when(recipes.getRecipeList(10)).thenReturn(recipe);
            when(player.getSkillLevel(CommonSkill.CREATE_DWARVEN.getId())).thenReturn(skillLevel);

            with(held ? List.of(row(0, 10, dwarven)) : List.of(), () -> {
                try (MockedStatic<RecipeData> data = mockStatic(RecipeData.class)) {
                    data.when(RecipeData::getInstance).thenReturn(recipes);

                    assertThat(RecipeBooks.canCraft(player, 10)).isEqualTo(expected);
                }
            });
        }
    }

    @Nested
    class Learn {
        @Test
        void learn_shouldKeepADwarvenRecipeForTheActiveClass_andACommonOneForAll() {
            when(player.getClassIndex()).thenReturn(1);

            with(List.of(row(0, 9, true)), () -> {
                RecipeBooks.learn(player, recipe(10, false));
                RecipeBooks.learn(player, recipe(11, true));
            });

            assertThat(rowsNow()).containsExactlyInAnyOrder(row(0, 9, true), row(0, 10, false), row(1, 11, true));
        }
    }

    @Nested
    class Forget {
        @Test
        void forget_shouldTakeTheRecipeAndItsShortcutsAway() {
            final Shortcut ofTheRecipe = shortcut(10, ShortcutType.RECIPE, 3);
            final Shortcut ofASkill = shortcut(10, ShortcutType.SKILL, 4);
            when(player.getAllShortcuts()).thenReturn(List.of(ofTheRecipe, ofASkill));

            with(List.of(row(0, 10, false), row(0, 11, true)), () -> RecipeBooks.forget(player, 10));

            assertThat(rowsNow()).containsExactly(row(0, 11, true));
            verify(player).deleteShortcut(3, 0);
            verify(player, never()).deleteShortcut(4, 0);
        }

        private static Shortcut shortcut(int id, ShortcutType type, int slot) {
            final Shortcut shortcut = mock(Shortcut.class);
            when(shortcut.getId()).thenReturn(id);
            when(shortcut.getType()).thenReturn(type);
            when(shortcut.getSlot()).thenReturn(slot);
            return shortcut;
        }
    }

    @Nested
    class CommonOf {
        @Test
        void commonOf_shouldLeaveOutARecipe_thatIsGoneFromTheDatapack() {
            final RecipeList known = recipe(10, false);
            final RecipeData recipes = mock(RecipeData.class);
            when(recipes.getRecipeList(10)).thenReturn(known);
            with(List.of(row(0, 10, false), row(0, 12, false)), () -> {
                try (MockedStatic<RecipeData> data = mockStatic(RecipeData.class)) {
                    data.when(RecipeData::getInstance).thenReturn(recipes);

                    assertThat(RecipeBooks.commonOf(player)).containsExactly(known);
                }
            });
        }
    }
}
