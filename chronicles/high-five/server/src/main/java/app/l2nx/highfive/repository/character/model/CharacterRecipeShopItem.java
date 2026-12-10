/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** @param sortOrder the position in the shop, from 1 */
@Table("character_recipe_shop_items")
@Builder(toBuilder = true)
public record CharacterRecipeShopItem(@Id @Embedded.Nullable Key id, long price, int sortOrder) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int recipeId) {}
}
