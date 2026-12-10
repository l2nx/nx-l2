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
 * @param lifeRemainingMs game time left, always above 0
 */
@Table("character_summons")
@Builder(toBuilder = true)
public record CharacterSummon(@Id @Embedded.Nullable Key id, int currentHp, int currentMp, long lifeRemainingMs) {
    @Builder(toBuilder = true)
    public record Key(UUID characterId, int summonSkillId) {}
}
