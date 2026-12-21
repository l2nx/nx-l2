/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.clan;

import app.l2nx.highfive.repository.character.model.CharacterClanMember;
import app.l2nx.highfive.repository.clan.model.ClanNotice;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import app.l2nx.highfive.repository.clan.model.ClanWar;
import app.l2nx.highfive.repository.clan.model.RankPrivilege;
import app.l2nx.highfive.repository.clan.model.SubPledgeRow;
import java.util.List;
import lombok.Builder;

/**
 * The rows of a clan the load read: they build the clan and are the first saved-rows of its aggregate.
 *
 * @param notice {@code null} when the clan has no notice row
 * @param wars the wars the clan declared
 * @param castleId 0 when the clan owns no castle
 */
@Builder(toBuilder = true)
public record StoredClan(
        ClanRow row,
        ClanNotice notice,
        List<RankPrivilege> privileges,
        List<SubPledgeRow> subPledges,
        List<ClanSkill> skills,
        List<ClanWar> wars,
        List<CharacterClanMember> members,
        int castleId) {
    public StoredClan {
        privileges = List.copyOf(privileges);
        subPledges = List.copyOf(subPledges);
        skills = List.copyOf(skills);
        wars = List.copyOf(wars);
        members = List.copyOf(members);
    }
}
