/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("character_recommendations")
@Builder(toBuilder = true)
public record CharacterRecommendation(@Id UUID characterId, int received, int leftToGive, long bonusTimeLeftMs) {}
