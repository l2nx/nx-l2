/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.recipe.model.RecipeBook;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RecipeBookTable implements PlayerTable<CharacterRecipe.Key, CharacterRecipe> {
    private final CharacterRecipeRepository recipes;

    @Override
    public String name() {
        return "character_recipes";
    }

    @Override
    public List<CharacterRecipe> read(Collection<UUID> characterIds) {
        return recipes.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterRecipe row) {
        return row.id().characterId();
    }

    @Override
    public CharacterRecipe.Key key(CharacterRecipe row) {
        return row.id();
    }

    @Override
    public List<CharacterRecipe> rows(Player player) {
        final RecipeBook book = RecipeBook.KEY.require(player);
        final List<CharacterRecipe> rows = new ArrayList<>();
        book.common().forEach(recipeId -> rows.add(row(player, 0, recipeId, false)));
        book.dwarven()
                .forEach((classIndex, recipeIds) ->
                        recipeIds.forEach(recipeId -> rows.add(row(player, classIndex, recipeId, true))));
        return rows;
    }

    private static CharacterRecipe row(Player player, int classIndex, int recipeId, boolean dwarven) {
        return CharacterRecipe.builder()
                .id(CharacterRecipe.Key.builder()
                        .characterId(player.getCharacterId())
                        .classIndex(classIndex)
                        .recipeId(recipeId)
                        .build())
                .dwarven(dwarven)
                .build();
    }
}
