/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan;

import app.l2nx.highfive.repository.clan.model.SubPledgeRow;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanSubPledgeRepository extends ListCrudRepository<SubPledgeRow, SubPledgeRow.Key> {
    @Query("SELECT * FROM clan_subpledges WHERE clan_id = :clanId")
    List<SubPledgeRow> findAllByClanId(UUID clanId);
}
