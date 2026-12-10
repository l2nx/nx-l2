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

/**
 * An unlock of the character, keyed by character and item template; the generated {@code id} column is left to the
 * database.
 */
@Table("character_transmogs")
public record CharacterTransmog(@Id @Embedded.Nullable Key id) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int itemTemplateId) {}
}
