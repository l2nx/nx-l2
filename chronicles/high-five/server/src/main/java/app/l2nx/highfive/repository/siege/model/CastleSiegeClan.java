/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege.model;

import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** A clan registered for a castle siege. */
@Table("castle_siege_clans")
@Builder(toBuilder = true)
public record CastleSiegeClan(@Id @Embedded.Nullable Key id, SiegeClanType side) {
    @Builder(toBuilder = true)
    public record Key(int castleId, UUID clanId) {}
}
