/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.mechanics.skill.ClassSkills;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.EnchantSkillLearn;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SkillsAtALostLevelTest {
    private static final int SKILL = 1_230;
    /** Its last step is learned at 74, the one before at 72, the first at 40. */
    private static final Map<Integer, Integer> LEARNED_AT = Map.of(28, 74, 27, 72, 1, 40);

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private int known;

    @ParameterizedTest(name = "step {0} at the level {1}: {2}")
    @CsvSource({"28, 65, 28", "28, 64, 27", "28, 40, 1", "101, 65, 101", "101, 64, 27", "101, 40, 1", "130, 64, 27"})
    void lower_shouldJudgeAnEnchantedSkill_asItsLastStep(int step, int level, int left) {
        known = step;

        checkAt(PlayerClass.ARCHMAGE, level);

        assertThat(known).isEqualTo(left);
    }

    @Test
    void lower_shouldTakeNothing_whenThePlayerHasRisenAgainInTime() {
        known = 101;

        checkAt(PlayerClass.ARCHMAGE, 65);
        checkAt(PlayerClass.ARCHMAGE, 76);

        assertThat(known).isEqualTo(101);
    }

    /** The level is that of the class in play, and only its skills are asked. */
    @Test
    void lower_shouldLeaveTheSkillOfAnotherClass() {
        known = 101;

        checkAt(PlayerClass.DUELIST, 40);

        assertThat(known).isEqualTo(101);
    }

    private void checkAt(PlayerClass inPlay, int level) {
        final Map<Integer, SkillLearn> tree = new HashMap<>();
        LEARNED_AT.forEach((of, at) -> {
            final SkillLearn learn = mock(SkillLearn.class);
            when(learn.getSkillId()).thenReturn(SKILL);
            when(learn.getSkillLevel()).thenReturn(of);
            when(learn.getGetLevel()).thenReturn(at);
            tree.put(of, learn);
        });
        final SkillTreeData trees = mock(SkillTreeData.class);
        when(trees.getClassSkill(eq(SKILL), anyInt(), eq(PlayerClass.ARCHMAGE)))
                .thenAnswer(call -> tree.get(call.<Integer>getArgument(1)));
        when(trees.getCompleteClassSkillTree(PlayerClass.ARCHMAGE)).thenReturn(tree);
        final SkillData data = mock(SkillData.class);
        when(data.getSkill(eq(SKILL), anyInt())).thenAnswer(call -> skill(call.getArgument(1)));
        final EnchantSkillLearn enchant = mock(EnchantSkillLearn.class);
        when(enchant.getBaseLevel()).thenReturn(28);
        final EnchantSkillGroupsData enchants = mock(EnchantSkillGroupsData.class);
        when(enchants.getSkillEnchantmentBySkillId(SKILL)).thenReturn(enchant);
        doReturn(level).when(player).getLevel();
        doReturn(inPlay).when(player).getPlayerClass();
        final Skill before = skill(known);

        try (MockedStatic<SkillTreeData> allTrees = mockStatic(SkillTreeData.class);
                MockedStatic<SkillData> allSkills = mockStatic(SkillData.class);
                MockedStatic<EnchantSkillGroupsData> allEnchants = mockStatic(EnchantSkillGroupsData.class);
                MockedStatic<Skills> skills = mockStatic(Skills.class);
                MockedStatic<LearnedSkills> learned = mockStatic(LearnedSkills.class)) {
            allTrees.when(SkillTreeData::getInstance).thenReturn(trees);
            allSkills.when(SkillData::getInstance).thenReturn(data);
            allEnchants.when(EnchantSkillGroupsData::getInstance).thenReturn(enchants);
            skills.when(() -> Skills.from(player, SkillSource.LEARNED)).thenReturn(Map.of(SKILL, before));
            learned.when(() -> LearnedSkills.learn(eq(player), any(Skill.class)))
                    .thenAnswer(call -> {
                        known = call.<Skill>getArgument(1).getLevel();
                        return null;
                    });
            WorldLoopExtension.runInPass(() -> ClassSkills.lower(player));
        }
    }

    private static Skill skill(int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(SKILL);
        when(skill.getLevel()).thenReturn(level);
        return skill;
    }
}
