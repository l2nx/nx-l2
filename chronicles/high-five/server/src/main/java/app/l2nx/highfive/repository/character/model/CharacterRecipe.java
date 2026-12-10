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

@Table("character_recipes")
@Builder(toBuilder = true)
public record CharacterRecipe(@Id @Embedded.Nullable Key id, boolean dwarven) {
    /** @param classIndex the class index of a dwarven recipe, {@code 0} for a common recipe */
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int classIndex, int recipeId) {}
}
