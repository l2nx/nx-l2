/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

/**
 * A war one clan declared on another; a war declared both ways is two rows.
 *
 * @param truceEndsAt {@code null} while the war goes on; the row of one that is over keeps the clans from the next until then
 */
@Table("clan_wars")
public record ClanWar(@Id @Embedded.Nullable Key id, Instant truceEndsAt) {
    /**
     * @param clanId the clan that declared the war
     */
    @Builder(toBuilder = true)
    public record Key(UUID clanId, UUID enemyClanId) {}
}
