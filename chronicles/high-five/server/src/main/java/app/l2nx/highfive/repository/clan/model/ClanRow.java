/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * The stored base of a clan. Ids of other rows and times are {@code null} for none.
 *
 * @param allyClanId the alliance leader clan; the leader clan points to itself
 * @param bidClanHallId the clan hall whose auction the clan bids at
 * @param allyPenaltyType set exactly when {@code allyPenaltyEndsAt} is
 */
@Table("clans")
@Builder(toBuilder = true)
public record ClanRow(
        @Id UUID id,
        String name,
        int clanLevel,
        int reputationScore,
        int bloodAllianceCount,
        int bloodOathCount,
        UUID leaderCharacterId,
        UUID newLeaderCharacterId,
        UUID allyClanId,
        String allyName,
        Integer crestId,
        Integer crestLargeId,
        Integer allyCrestId,
        Integer bidClanHallId,
        Instant allyPenaltyEndsAt,
        Integer allyPenaltyType,
        Instant characterPenaltyEndsAt,
        Instant dissolvingEndsAt,
        Instant dissolutionBanEndsAt,
        Instant hallSaleBanEndsAt) {}
