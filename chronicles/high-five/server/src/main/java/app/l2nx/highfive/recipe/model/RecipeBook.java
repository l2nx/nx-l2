/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.util.List;
import java.util.Map;

/**
 * The recipes a player has learned, by their ids. It never changes: a change puts another book in its place.
 * @param common for all classes of the player
 * @param dwarven by the index of the class that learned them
 */
public record RecipeBook(List<Integer> common, Map<Integer, List<Integer>> dwarven) {
    public static final ComponentKey<RecipeBook> KEY = ComponentKey.of(RecipeBook.class);

    public RecipeBook {
        common = List.copyOf(common);
        dwarven = Map.copyOf(dwarven);
    }

    public List<Integer> dwarvenIdsOf(int classIndex) {
        return dwarven.getOrDefault(classIndex, List.of());
    }
}
