/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.recipe.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRecipeRepository extends ListCrudRepository<CharacterRecipe, CharacterRecipe.Key> {
    default List<CharacterRecipe> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_recipes WHERE character_id IN (:characterIds)")
    List<CharacterRecipe> findAllByCharacterIds(Collection<UUID> characterIds);
}
