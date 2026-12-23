/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.SocialClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanSkillGrantsTest {
    private static final int BOB = 2;
    private static final int GUARD = Clan.SUBUNIT_ROYAL1;

    private final Skill clanBody = skill(370);
    private final Skill clanSoul = skill(372);
    private final Skill ofTheGuard = skill(611);
    private final Skill ofTheMainUnit = skill(612);

    private final Clan clan = mock(Clan.class);
    private final ClanMember bobsMembership = mock(ClanMember.class);
    private final Player bob = mock(Player.class);
    private final Map<Integer, Skill> bobsSkills = new HashMap<>();
    private final ClanSubunits subunits = new ClanSubunits();
    private final ClanSkills skills = new ClanSkills(subunits);
    private MockedStatic<SkillTreeData> trees;

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(1);
        return skill;
    }

    private static SkillLearn from(SocialClass socialClass) {
        final SkillLearn learn = mock(SkillLearn.class);
        when(learn.getSocialClass()).thenReturn(socialClass);
        return learn;
    }

    /** Bob is in the main unit of a clan of level 8, a baron. */
    @BeforeEach
    void clanWithAGuard() {
        final SkillLearn apprentice = from(SocialClass.APPRENTICE);
        final SkillLearn baron = from(SocialClass.BARON);
        final SkillLearn knight = from(SocialClass.KNIGHT);
        final SkillTreeData data = mock(SkillTreeData.class);
        when(data.getPledgeSkill(370, 1)).thenReturn(apprentice);
        when(data.getPledgeSkill(372, 1)).thenReturn(baron);
        when(data.getSubPledgeSkill(anyInt(), anyInt())).thenReturn(knight);
        trees = mockStatic(SkillTreeData.class);
        trees.when(SkillTreeData::getInstance).thenReturn(data);

        when(clan.getLevel()).thenReturn(8);
        when(clan.getSkills()).thenReturn(skills);
        when(clan.getSubunits()).thenReturn(subunits);
        when(clan.getClanMember(BOB)).thenReturn(bobsMembership);
        when(clan.getOnlineMembers(0)).thenReturn(List.of(bob));
        when(bobsMembership.getClan()).thenReturn(clan);
        when(bobsMembership.getObjectId()).thenReturn(BOB);
        when(bob.getObjectId()).thenReturn(BOB);
        when(bob.getClan()).thenReturn(clan);
        when(bob.addSkill(any(), anyBoolean())).thenAnswer(call -> {
            final Skill added = call.getArgument(0);
            return bobsSkills.put(added.getId(), added);
        });
        when(bob.removeSkill(any(Skill.class), anyBoolean()))
                .thenAnswer(call -> bobsSkills.remove(call.<Skill>getArgument(0).getId()));
        when(bob.getKnownSkill(anyInt())).thenAnswer(call -> bobsSkills.get(call.<Integer>getArgument(0)));
        when(bob.getSkillLevel(anyInt()))
                .thenAnswer(call -> bobsSkills.containsKey(call.<Integer>getArgument(0)) ? 1 : -1);
        WorldLoopExtension.runInPass(() -> {
            subunits.add(new ClanSubunit(GUARD, "Guard", 0));
            skills.add(ClanSkills.CLAN_WIDE, clanBody);
            skills.add(ClanSkills.CLAN_WIDE, clanSoul);
            skills.add(GUARD, ofTheGuard);
            skills.add(0, ofTheMainUnit);
            ClanSkillGrants.give(bob);
        });
    }

    @AfterEach
    void close() {
        trees.close();
    }

    private void refresh() {
        WorldLoopExtension.runInPass(() -> ClanSkillGrants.refresh(bob));
    }

    @ParameterizedTest(name = "unit {0} of a clan of level {1}")
    @CsvSource({"100, 8, 370 611", "-1, 8, 370", "0, 7, 370 612", "0, 8, 370 372 612"})
    void refresh_shouldLeaveWhatTheNextLoginWouldGive(int unit, int level, String expected) {
        when(bobsMembership.getPledgeType()).thenReturn(unit);
        when(clan.getLevel()).thenReturn(level);

        refresh();

        final List<Integer> ids =
                List.of(expected.split(" ")).stream().map(Integer::valueOf).toList();
        assertThat(bobsSkills.keySet()).containsExactlyInAnyOrderElementsOf(ids);
    }

    @Test
    void refresh_shouldTellNothing_whenNothingHasChanged() {
        refresh();

        verify(bob, never()).sendSkillList();
    }

    // They are taken for the game, and given again after it.
    @Test
    void skills_shouldWait_whileThePlayerIsInAnOlympiadGame() {
        WorldLoopExtension.runInPass(() -> ClanSkillGrants.take(bob, clan));
        when(bob.isInOlympiadMode()).thenReturn(true);

        refresh();
        WorldLoopExtension.runInPass(() -> ClanSkillGrants.give(bob));

        assertThat(bobsSkills).isEmpty();
    }

    @ParameterizedTest(name = "in the academy: {0}")
    @ValueSource(booleans = {false, true})
    void learnedSkill_shouldGoOnlyToThoseWhoseClassAllowsIt(boolean inTheAcademy) {
        when(bobsMembership.getPledgeType()).thenReturn(inTheAcademy ? Clan.SUBUNIT_ACADEMY : 0);
        final Skill luck = skill(390);
        final SkillLearn viscount = from(SocialClass.BARON);
        when(SkillTreeData.getInstance().getPledgeSkill(390, 1)).thenReturn(viscount);

        WorldLoopExtension.runInPass(() -> ClanSkillGrants.learn(clan, luck));
        WorldLoopExtension.passAfter(Duration.ZERO);

        assertThat(bobsSkills.containsKey(390)).isEqualTo(!inTheAcademy);
        verify(bob, times(1)).sendSkillList();
    }
}
