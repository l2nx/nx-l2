/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** The headquarters of an attacker in a siege under way. */
@Table("castle_siege_headquarters")
@Builder(toBuilder = true)
public record CastleSiegeHeadquarters(@Id @Embedded.Nullable Key id, int heading, boolean advanced) {
    @Builder(toBuilder = true)
    public record Key(int castleId, UUID clanId, int x, int y, int z) {}
}
