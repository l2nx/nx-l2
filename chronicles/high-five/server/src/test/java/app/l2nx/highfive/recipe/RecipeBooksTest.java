/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.recipe.repository.CharacterRecipe;
import app.l2nx.highfive.recipe.repository.CharacterRecipeRepository;
import app.l2nx.highfive.recipe.repository.RecipeBookTable;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import java.util.List;
import java.util.Map;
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
        when(stored.findAllByCharacterIds(List.of(CHARACTER_ID))).thenReturn(rows);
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

    @Test
    void classRemoved_shouldForgetTheDwarvenRecipesOfThatClassOnly() {
        with(
                List.of(row(0, 10, false), row(1, 11, true), row(2, 12, true)),
                () -> new RecipeBooks(table).classRemoved(player, 1));

        assertThat(rowsNow()).containsExactlyInAnyOrder(row(0, 10, false), row(2, 12, true));
    }

    @Nested
    class Holds {
        @Test
        void holds_shouldKnowADwarvenRecipe_onlyInTheClassThatLearnedIt() {
            with(List.of(row(0, 10, false), row(1, 11, true)), () -> {});

            assertThat(holds(10)).as("common").isTrue();
            assertThat(holds(11)).as("dwarven of another class").isFalse();
            WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));

            assertThat(holds(10)).as("common in the other class").isTrue();
            assertThat(holds(11)).as("dwarven of the class").isTrue();
        }
    }

    @Nested
    class HasSkillFor {
        @ParameterizedTest(name = "dwarven {0}, skills: dwarven {1}, common {2}: {3}")
        @CsvSource({"true, 3, 0, true", "true, 2, 9, false", "false, 0, 3, true", "false, 9, 2, false"})
        void hasSkillFor_shouldAskTheSkillOfTheKindOfRecipe(
                boolean dwarven, int dwarvenSkill, int commonSkill, boolean expected) {
            final RecipeList recipe = recipe(10, dwarven);
            when(recipe.getLevel()).thenReturn(3);
            when(player.getSkillLevel(CommonSkill.CREATE_DWARVEN.getId())).thenReturn(dwarvenSkill);
            when(player.getSkillLevel(CommonSkill.CREATE_COMMON.getId())).thenReturn(commonSkill);

            final boolean actual = WorldLoopExtension.callInPass(() -> RecipeBooks.hasSkillFor(player, recipe));

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class Learn {
        @Test
        void learn_shouldKeepADwarvenRecipeForTheActiveClass_andACommonOneForAll() {
            WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));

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
            when(player.getPort()).thenReturn(mock(ClientPort.class));

            with(List.of(row(0, 10, false), row(0, 11, true)), () -> {
                final CharacterShortcut ofASkill = shortcut(0, 10).toBuilder()
                        .id(shortcut(0, 10).id().toBuilder().slot(4).build())
                        .shortcutType(ShortcutType.SKILL)
                        .build();
                Shortcuts.load(player, Map.of(0, List.of(shortcut(0, 10), ofASkill), 1, List.of(shortcut(1, 10))));
                RecipeBooks.forget(player, 10);

                assertThat(Shortcuts.rows(player)).containsExactly(ofASkill);
            });

            assertThat(rowsNow()).containsExactly(row(0, 11, true));
        }

        @Test
        void forget_shouldLeaveTheShortcutOfADwarvenRecipe_toAnotherClassThatKnowsIt() {
            when(player.getPort()).thenReturn(mock(ClientPort.class));

            with(List.of(row(0, 11, true), row(1, 11, true)), () -> {
                Shortcuts.load(player, Map.of(0, List.of(shortcut(0, 11)), 1, List.of(shortcut(1, 11))));
                RecipeBooks.forget(player, 11);

                assertThat(Shortcuts.rows(player)).containsExactly(shortcut(1, 11));
            });
        }

        private static CharacterShortcut shortcut(int classIndex, int recipeId) {
            return CharacterShortcut.builder()
                    .id(CharacterShortcut.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .page(0)
                            .slot(3)
                            .build())
                    .shortcutType(ShortcutType.RECIPE)
                    .targetId(recipeId)
                    .build();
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
