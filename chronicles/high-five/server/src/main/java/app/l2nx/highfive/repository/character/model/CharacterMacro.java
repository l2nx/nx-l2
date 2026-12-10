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

/** @param commands the serialized command list as {@code MacroList} writes it */
@Table("character_macros")
@Builder(toBuilder = true)
public record CharacterMacro(
        @Id @Embedded.Nullable Key id, int icon, String name, String description, String acronym, String commands) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int macroId) {}
}
