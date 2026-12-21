/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param ownerClanId {@code null} for none
 * @param siegeAt {@code null} when no siege is scheduled
 * @param registrationEndsAt {@code null} for none
 * @param manorPeriodStartedAt the scheduled moment of the last manor period change, {@code null} before the first one
 */
@Table("castle_states")
@Builder(toBuilder = true)
public record CastleState(
        @Id int castleId,
        UUID ownerClanId,
        int taxPercent,
        long treasury,
        Instant siegeAt,
        Instant registrationEndsAt,
        boolean registrationOver,
        boolean showNpcCrest,
        int ticketBuyCount,
        Instant manorPeriodStartedAt) {}
