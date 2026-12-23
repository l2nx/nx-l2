/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.recipe.model.RecipeBook;
import app.l2nx.highfive.recipe.repository.CharacterRecipe;
import app.l2nx.highfive.recipe.repository.RecipeBookTable;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.Shortcuts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The recipes a player can craft from. A common recipe is known to all classes of the player, a dwarven one only to the
 * class that learned it. It is kept by the index of the class, so a class that replaces a subclass finds the recipes of
 * the one before it.
 */
@Component
@RequiredArgsConstructor
public class RecipeBooks implements PlayerLifecycle {
    private final RecipeBookTable table;

    public static List<RecipeList> commonOf(Player player) {
        return recipes(RecipeBook.KEY.get(player).common());
    }

    /** Those of the active class. */
    public static List<RecipeList> dwarvenOf(Player player) {
        return recipes(
                RecipeBook.KEY.get(player).dwarvenIdsOf(PlayerClasses.of(player).getIndex()));
    }

    /** The active class can craft from the recipe. */
    public static boolean holds(Player player, int recipeId) {
        final RecipeBook book = RecipeBook.KEY.get(player);
        return book.common().contains(recipeId)
                || book.dwarvenIdsOf(PlayerClasses.of(player).getIndex()).contains(recipeId);
    }

    /** The active class has the skill for the recipe, whether it holds the recipe or not. */
    public static boolean hasSkillFor(Player player, RecipeList recipe) {
        return recipe.getLevel()
                <= (recipe.isDwarvenRecipe() ? dwarvenCraftLevelOf(player) : commonCraftLevelOf(player));
    }

    /** The caller has checked that the player does not hold the recipe yet and has room for it. */
    public static void learn(Player player, RecipeList recipe) {
        final RecipeBook book = RecipeBook.KEY.get(player);
        if (recipe.isDwarvenRecipe()) {
            final List<Integer> known =
                    book.dwarvenIdsOf(PlayerClasses.of(player).getIndex());
            change(player, book.common(), with(known, recipe.getId()));
        } else {
            change(
                    player,
                    with(book.common(), recipe.getId()),
                    book.dwarvenIdsOf(PlayerClasses.of(player).getIndex()));
        }
    }

    /** Takes the recipe out of the book, and its shortcuts away. */
    public static void forget(Player player, int recipeId) {
        final RecipeBook book = RecipeBook.KEY.get(player);
        change(
                player,
                without(book.common(), recipeId),
                without(book.dwarvenIdsOf(PlayerClasses.of(player).getIndex()), recipeId));
        if (book.common().contains(recipeId)) {
            Shortcuts.forget(player, ShortcutType.RECIPE, recipeId);
        } else {
            Shortcuts.forgetInActiveClass(player, ShortcutType.RECIPE, recipeId);
        }
    }

    public static int commonLimitOf(Player player) {
        return PlayerConfig.COMMON_RECIPE_LIMIT + (int) player.calcStat(Stat.REC_C_LIM, 0, null, null);
    }

    public static int dwarvenLimitOf(Player player) {
        return PlayerConfig.DWARF_RECIPE_LIMIT + (int) player.calcStat(Stat.REC_D_LIM, 0, null, null);
    }

    /** @return 0 for a player who cannot craft from common recipes */
    public static int commonCraftLevelOf(Player player) {
        return player.getSkillLevel(CommonSkill.CREATE_COMMON.getId());
    }

    /** @return 0 for a player who cannot craft from dwarven recipes */
    public static int dwarvenCraftLevelOf(Player player) {
        return player.getSkillLevel(CommonSkill.CREATE_DWARVEN.getId());
    }

    @Override
    public void loaded(Player player, SavedRows rows) {
        final List<Integer> common = new ArrayList<>();
        final Map<Integer, List<Integer>> dwarven = new HashMap<>();
        for (CharacterRecipe row : rows.of(table)) {
            final List<Integer> known =
                    row.dwarven() ? dwarven.computeIfAbsent(row.id().classIndex(), _ -> new ArrayList<>()) : common;
            known.add(row.id().recipeId());
        }
        RecipeBook.KEY.attach(player, new RecipeBook(common, dwarven));
    }

    @Override
    public void classRemoved(Player player, int classIndex) {
        final RecipeBook book = RecipeBook.KEY.get(player);
        final Map<Integer, List<Integer>> dwarven = new HashMap<>(book.dwarven());
        dwarven.remove(classIndex);
        RecipeBook.KEY.attach(player, new RecipeBook(book.common(), dwarven));
    }

    /** Replaces the common recipes and the dwarven ones of the active class; those of the other classes stay. */
    private static void change(Player player, List<Integer> common, List<Integer> dwarvenOfClass) {
        final Map<Integer, List<Integer>> dwarven =
                new HashMap<>(RecipeBook.KEY.get(player).dwarven());
        dwarven.put(PlayerClasses.of(player).getIndex(), dwarvenOfClass);
        RecipeBook.KEY.attach(player, new RecipeBook(common, dwarven));
    }

    private static List<Integer> with(List<Integer> known, int recipeId) {
        return Stream.concat(known.stream(), Stream.of(recipeId)).toList();
    }

    private static List<Integer> without(List<Integer> known, int recipeId) {
        return known.stream().filter(id -> id != recipeId).toList();
    }

    // A learned recipe may be gone from the datapack; its row stays.
    private static List<RecipeList> recipes(List<Integer> ids) {
        return ids.stream()
                .map(RecipeData.getInstance()::getRecipeList)
                .filter(Objects::nonNull)
                .toList();
    }
}
