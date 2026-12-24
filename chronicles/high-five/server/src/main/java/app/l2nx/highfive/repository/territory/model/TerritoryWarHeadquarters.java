/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.territory.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/** What a clan has put up in the war under way. */
@Table("territory_war_headquarters")
@Builder(toBuilder = true)
public record TerritoryWarHeadquarters(
        @Id @Embedded.Nullable Key id, int x, int y, int z, int heading) {
    @Builder(toBuilder = true)
    public record Key(UUID clanId, boolean outpost) {}
}
