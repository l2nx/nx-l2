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

@Table("territory_registrations")
@Builder(toBuilder = true)
public record TerritoryRegistration(@Id @Embedded.Nullable Key id, TerritoryRegistrantType registrantType) {
    /**
     * @param registrantId the clan for {@link TerritoryRegistrantType#CLAN}, the character for a mercenary
     */
    @Builder(toBuilder = true)
    public record Key(int castleId, UUID registrantId) {}
}
