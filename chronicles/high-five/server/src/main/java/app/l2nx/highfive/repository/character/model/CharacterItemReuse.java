/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** @param reuseEndsAt wall-clock instant: the reuse keeps running while the character is offline */
@Table("character_item_reuse_saves")
@Builder(toBuilder = true)
public record CharacterItemReuse(
        @Id @Embedded.Nullable Key id, int itemTemplateId, long reuseDelayMs, Instant reuseEndsAt) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, UUID itemId) {}
}
