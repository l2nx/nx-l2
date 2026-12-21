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

@Table("clan_rank_privileges")
@Builder(toBuilder = true)
public record RankPrivilege(@Id @Embedded.Nullable Key id, int privilegeMask) {
    /**
     * @param powerGrade 1 to 9
     */
    @Builder(toBuilder = true)
    public record Key(UUID clanId, int powerGrade) {}
}
