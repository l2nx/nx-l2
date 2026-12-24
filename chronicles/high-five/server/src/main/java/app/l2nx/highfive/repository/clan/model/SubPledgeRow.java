/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * @param leaderCharacterId {@code null} for none; the academy never has one
 */
@Table("clan_subpledges")
@Builder(toBuilder = true)
public record SubPledgeRow(@Id @Embedded.Nullable Key id, String name, UUID leaderCharacterId, boolean reinforced) {
    @Builder(toBuilder = true)
    public record Key(UUID clanId, int pledgeType) {}
}
