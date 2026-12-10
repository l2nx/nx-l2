/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.social.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_relations")
public record CharacterRelation(@Id @Embedded.Nullable Key id) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, UUID targetCharacterId, RelationType relation) {}
}
