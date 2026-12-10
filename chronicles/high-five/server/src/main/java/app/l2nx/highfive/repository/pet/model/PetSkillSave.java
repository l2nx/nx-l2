/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.pet.model;

import lombok.Builder;
import org.springframework.data.relational.core.mapping.Table;

/**
 * An effect of a pet, in the game time of the pet's {@code effectsSavedAtGameMs}.
 *
 * @param endsAtGameMs {@code null} for an effect without a duration
 */
@Table("character_pet_skill_saves")
@Builder(toBuilder = true)
public record PetSkillSave(int skillId, int skillLevel, Long endsAtGameMs, long tickOriginGameMs) {}
