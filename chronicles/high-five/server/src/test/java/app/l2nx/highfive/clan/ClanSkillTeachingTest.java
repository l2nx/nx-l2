/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clan.view.ClanChanged;
import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanSkillsShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.skill.Skill;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ClanSkillTeachingTest {
    private final Clan clan = mock(Clan.class);
    private final Player leader = mock(Player.class);

    /** The client takes the reputation in the window of skills from it, and that window goes out in the same pass. */
    @Test
    void teach_shouldTellTheLeaderTheReputationThatIsLeft() {
        when(clan.getLeaderPlayer()).thenReturn(leader);
        when(clan.getReputationScore()).thenReturn(94_900);

        try (MockedStatic<ClanSkillGrants> _ = mockStatic(ClanSkillGrants.class);
                MockedStatic<ClanSkillsShown> _ = mockStatic(ClanSkillsShown.class)) {
            new ClanSkillTeaching().teach(clan, null, mock(Skill.class));
        }

        verify(leader).tell(new ClanChanged(ClanDetails.of(clan)));
    }
}
