/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.minigame.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A lottery, the running one or a finished draw.
 *
 * @param winningMask1 the drawn numbers, encoded as a ticket's enchant level and second custom type
 *     ({@code winningMask2}); {@code null} with the prizes until the draw
 */
@Table("lotteries")
@Builder(toBuilder = true)
public record Lottery(
        @Id int id,
        Instant endsAt,
        long prizePool,
        long nextPrizePool,
        boolean finished,
        Integer winningMask1,
        Integer winningMask2,
        Long firstPrize,
        Long secondPrize,
        Long thirdPrize) {}
