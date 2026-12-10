/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.highfive.repository.character.model.CharacterRecipe;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface CharacterRecipeRepository extends ListCrudRepository<CharacterRecipe, CharacterRecipe.Key> {
    @Query("SELECT * FROM character_recipes WHERE character_id = :characterId")
    List<CharacterRecipe> findAllByCharacterId(UUID characterId);
}
