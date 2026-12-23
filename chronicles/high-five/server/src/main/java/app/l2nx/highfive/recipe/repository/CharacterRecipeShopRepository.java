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

public interface CharacterRecipeShopRepository
        extends ListCrudRepository<CharacterRecipeShopItem, CharacterRecipeShopItem.Key> {
    default List<CharacterRecipeShopItem> findAllByCharacterId(UUID characterId) {
        return findAllByCharacterIds(List.of(characterId));
    }

    @Query("SELECT * FROM character_recipe_shop_items WHERE character_id IN (:characterIds) ORDER BY sort_order")
    List<CharacterRecipeShopItem> findAllByCharacterIds(Collection<UUID> characterIds);
}
