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
 * @param ownedSince when the owner took the fort, {@code null} for none
 * @param siegeAt {@code null} when no siege is scheduled
 * @param contractState 0 not decided, 1 independent, 2 contracted with {@code contractedCastleId}
 * @param contractedCastleId {@code null} for none
 */
@Table("fort_states")
@Builder(toBuilder = true)
public record FortState(
        @Id int fortId,
        UUID ownerClanId,
        Instant ownedSince,
        Instant siegeAt,
        int contractState,
        Integer contractedCastleId,
        int supplyLevel) {}
