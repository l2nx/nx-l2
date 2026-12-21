/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence.model;

import java.time.Instant;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A paid function of a clan hall, auctionable or siegable.
 *
 * @param rateMs fee period in milliseconds
 * @param endsAt when the paid period ends, {@code null} before the first fee is charged
 */
@Table("clan_hall_functions")
@Builder(toBuilder = true)
public record ClanHallFunctionRow(
        @Id @Embedded.Nullable Key id, int functionLevel, int lease, long rateMs, Instant endsAt) {
    @Builder(toBuilder = true)
    public record Key(int clanHallId, int functionType) {}
}
