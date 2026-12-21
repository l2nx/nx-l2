/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character.model;

import java.time.LocalDate;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param dailyResetOn the server-local day of the last daily reset applied, {@code null} before the first: the reset
 *     of a day it already carries is skipped
 */
@Table("character_recommendations")
@Builder(toBuilder = true)
public record CharacterRecommendation(
        @Id UUID characterId, int received, int leftToGive, long bonusTimeLeftMs, LocalDate dailyResetOn) {}
