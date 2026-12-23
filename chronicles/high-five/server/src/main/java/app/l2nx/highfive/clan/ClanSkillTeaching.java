/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.clan.view.ClanSkillsShown;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.skill.ClanTeaching;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class ClanSkillTeaching implements ClanTeaching {
    @Override
    public boolean isNext(Clan clan, int subunit, Skill skill) {
        return clan.getSkills().isNextForUnit(subunit, skill.getId(), skill.getLevel());
    }

    @Override
    public void teach(Clan clan, @Nullable Integer subunit, Skill skill) {
        ClanSkillGrants.learn(clan, subunit == null ? ClanSkills.CLAN_WIDE : subunit, skill);
        clan.broadcastToOnlineMembers(ClanSkillsShown.of(clan));
    }
}
