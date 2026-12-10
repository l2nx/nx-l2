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

/**
 * @param endsAtGameMs game time the effect ends at, {@code null} for a {@code REUSE} row and for an effect without a
 *     duration
 * @param tickOriginGameMs game time the effect tick schedule counts from, {@code null} for a {@code REUSE} row
 * @param frozenAtGameMs game time the effects of a class not in play stopped at, read against instead of the
 *     character's {@code effectsSavedAtGameMs}; {@code null} for the class in play and for a {@code REUSE} row
 * @param buffOrder the position among the saves of its class, from 1: the order the effects are given back in
 */
@Table("character_skill_saves")
@Builder(toBuilder = true)
public record CharacterSkillSave(
        @Id @Embedded.Nullable Key id,
        SkillRestoreType restoreType,
        Long endsAtGameMs,
        Long tickOriginGameMs,
        Long frozenAtGameMs,
        long reuseDelayMs,
        Instant reuseEndsAt,
        int buffOrder) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int classIndex, int skillId, int skillLevel) {}
}
