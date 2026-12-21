/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.sevensigns.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param cabal {@code null} after the cycle reset until the character signs up again, as {@code seal}
 */
@Table("seven_signs_participants")
@Builder(toBuilder = true)
public record SevenSignsParticipant(
        @Id UUID characterId,
        Cabal cabal,
        Seal seal,
        int redStones,
        int greenStones,
        int blueStones,
        long ancientAdenaAmount,
        long contributionScore) {}
