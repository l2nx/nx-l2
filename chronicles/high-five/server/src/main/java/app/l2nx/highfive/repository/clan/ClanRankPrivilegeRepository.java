/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan;

import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanRankPrivilegeRepository extends ListCrudRepository<RankPrivilege, RankPrivilege.Key> {
    @Query("SELECT * FROM clan_rank_privileges WHERE clan_id = :clanId")
    List<RankPrivilege> findAllByClanId(UUID clanId);
}
