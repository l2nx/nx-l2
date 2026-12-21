/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface ClanHallFunctionRepository extends ListCrudRepository<ClanHallFunctionRow, ClanHallFunctionRow.Key> {
    @Query("SELECT * FROM clan_hall_functions WHERE clan_hall_id = :clanHallId")
    List<ClanHallFunctionRow> findAllByClanHallId(int clanHallId);

    /** A hall left without an owner outside the game (its clan deleted) keeps no functions for the next owner. */
    @Modifying
    @Query("""
        DELETE FROM clan_hall_functions f
        WHERE NOT EXISTS (
                SELECT 1 FROM clan_hall_states s
                WHERE s.clan_hall_id = f.clan_hall_id AND s.owner_clan_id IS NOT NULL)
            AND NOT EXISTS (
                SELECT 1 FROM siegable_clan_hall_states s
                WHERE s.clan_hall_id = f.clan_hall_id AND s.owner_clan_id IS NOT NULL)\
        """)
    int deleteOfUnownedHalls();
}
