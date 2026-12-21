/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.sevensigns.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The best score of a cabal in one festival of a cycle.
 *
 * @param scoredAt {@code null} while nobody scored
 * @param memberIds the scoring party
 * @param paidMemberIds the members who have claimed their share of the bonus
 */
@Table("seven_signs_festival_scores")
@Builder(toBuilder = true)
public record SevenSignsFestivalScore(
        @Id @Embedded.Nullable Key id, Instant scoredAt, int score, List<UUID> memberIds, List<UUID> paidMemberIds) {
    public SevenSignsFestivalScore {
        memberIds = List.copyOf(memberIds);
        paidMemberIds = List.copyOf(paidMemberIds);
    }

    @Builder(toBuilder = true)
    public record Key(int cycle, int festivalId, Cabal cabal) {}
}
