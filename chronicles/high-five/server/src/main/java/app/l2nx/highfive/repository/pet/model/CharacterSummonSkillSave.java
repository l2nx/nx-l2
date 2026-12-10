/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.pet.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param remainingMs {@code null} for an effect without a duration
 * @param buffIndex the position in the order the effects are applied in, from 1
 */
@Table("character_summon_skill_saves")
@Builder(toBuilder = true)
public record CharacterSummonSkillSave(
        @Id @Embedded.Nullable Key id, Long remainingMs, long tickPhaseMs, int buffIndex) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int classIndex, int summonSkillId, int skillId, int skillLevel) {}
}
