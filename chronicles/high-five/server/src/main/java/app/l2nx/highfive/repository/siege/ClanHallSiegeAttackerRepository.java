/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege;

import app.l2nx.highfive.repository.siege.model.ClanHallSiegeAttacker;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanHallSiegeAttackerRepository
        extends ListCrudRepository<ClanHallSiegeAttacker, ClanHallSiegeAttacker.Key> {
    @Query("SELECT * FROM clan_hall_siege_attackers WHERE clan_hall_id = :clanHallId")
    List<ClanHallSiegeAttacker> findAllByClanHallId(int clanHallId);
}
