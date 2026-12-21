/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan;

import app.l2nx.highfive.repository.clan.model.ClanRow;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanRepository extends ListCrudRepository<ClanRow, UUID> {
    /** ON DELETE SET NULL of {@code ally_clan_id} cannot clear the columns that only make sense with an alliance. */
    @Modifying
    @Query("""
        UPDATE clans
        SET ally_name = NULL, ally_crest_id = NULL
        WHERE ally_clan_id IS NULL AND (ally_name IS NOT NULL OR ally_crest_id IS NOT NULL)\
        """)
    int clearAllianceLeftovers();
}
