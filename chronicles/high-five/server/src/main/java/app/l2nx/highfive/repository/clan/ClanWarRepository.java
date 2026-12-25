/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan;

import app.l2nx.highfive.repository.clan.model.ClanWar;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanWarRepository extends ListCrudRepository<ClanWar, ClanWar.Key> {
    /** The wars the clan declared, and those that are over but for the truce: the rows its aggregate holds. */
    @Query("SELECT * FROM clan_wars WHERE clan_id = :clanId")
    List<ClanWar> findAllByClanId(UUID clanId);
}
