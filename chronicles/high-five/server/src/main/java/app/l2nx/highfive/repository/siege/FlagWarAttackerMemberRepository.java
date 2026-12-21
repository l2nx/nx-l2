/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.siege;

import app.l2nx.highfive.repository.siege.model.FlagWarAttackerMember;
import java.util.List;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;

public interface FlagWarAttackerMemberRepository
        extends ListCrudRepository<FlagWarAttackerMember, FlagWarAttackerMember.Key> {
    @Query("SELECT * FROM siegable_hall_flag_war_attacker_members WHERE clan_hall_id = :clanHallId")
    List<FlagWarAttackerMember> findAllByClanHallId(int clanHallId);
}
