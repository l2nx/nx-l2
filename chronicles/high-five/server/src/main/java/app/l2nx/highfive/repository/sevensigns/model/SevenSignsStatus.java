/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.sevensigns.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The one status row of the Seven Signs.
 *
 * @param id always {@code 0}; boxed, since Spring Data JDBC takes a primitive {@code 0} for a key the database
 *     generates and leaves it out of the insert
 * @param savedAt when the running server last changed the period, {@code null} before the first change
 * @param previousWinner {@code null} for a tie, as the seal owners for an unclaimed seal
 */
@Table("seven_signs_status")
@Builder(toBuilder = true)
public record SevenSignsStatus(
        @Id Integer id,
        int currentCycle,
        int festivalCycle,
        SevenSignsPeriod activePeriod,
        Instant savedAt,
        Cabal previousWinner,
        long dawnStoneScore,
        int dawnFestivalScore,
        long duskStoneScore,
        int duskFestivalScore,
        Cabal avariceOwner,
        Cabal gnosisOwner,
        Cabal strifeOwner,
        int avariceDawnScore,
        int gnosisDawnScore,
        int strifeDawnScore,
        int avariceDuskScore,
        int gnosisDuskScore,
        int strifeDuskScore,
        @Column("accumulated_bonus_0") int accumulatedBonus0,
        @Column("accumulated_bonus_1") int accumulatedBonus1,
        @Column("accumulated_bonus_2") int accumulatedBonus2,
        @Column("accumulated_bonus_3") int accumulatedBonus3,
        @Column("accumulated_bonus_4") int accumulatedBonus4) {}
