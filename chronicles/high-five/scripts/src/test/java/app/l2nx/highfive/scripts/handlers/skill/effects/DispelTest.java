/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.effects;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
class DispelTest {
    private final Player caster = mock(Player.class);
    private final Player target = mock(Player.class);
    private final EffectList effects = mock(EffectList.class);
    private final RandomGenerator dice = mock(RandomGenerator.class);

    @BeforeEach
    void setUp() {
        when(target.isPlayer()).thenReturn(true);
        when(target.asPlayer()).thenReturn(target);
        when(target.getEffectList()).thenReturn(effects);
    }

    @Nested
    class All {
        private final DispelAll dispel = new DispelAll(new StatSet(Map.of("name", "DispelAll")), null);

        @ParameterizedTest(name = "a raid: {0}, dead: {1}")
        @CsvSource({"false, false", "true, false", "false, true"})
        void onStart_shouldEndEveryEffect_ofARaidAndOfTheDeadToo(boolean raid, boolean dead) {
            when(target.isRaid()).thenReturn(raid);
            when(target.isDead()).thenReturn(dead);

            rolling(0, () -> dispel.onStart(caster, target, null));

            verify(target).stopAllEffects();
        }
    }

    @Nested
    class ByCategory {
        private final BuffInfo oldest = curse();
        private final BuffInfo middle = curse();
        private final BuffInfo youngest = curse();

        @BeforeEach
        void curseTheTarget() {
            doAnswer(call -> {
                        call.<List<BuffInfo>>getArgument(0).addAll(List.of(oldest, middle, youngest));
                        return null;
                    })
                    .when(effects)
                    .collectDebuffs(any());
        }

        /** Here a roll equal to the chance still counts. */
        @ParameterizedTest(name = "a roll of {0} at a chance of 30: {1}")
        @CsvSource({"30, 1", "31, 0"})
        void onStart_shouldRollForEachCurse(int roll, int ended) {
            rolling(roll, () -> cureOf(3).onStart(caster, target, null));

            verify(effects, times(ended)).stopSkillEffects(SkillFinishType.REMOVED, oldest.getSkill());
            verify(effects, times(ended)).stopSkillEffects(SkillFinishType.REMOVED, middle.getSkill());
            verify(effects, times(ended)).stopSkillEffects(SkillFinishType.REMOVED, youngest.getSkill());
            verify(dice, times(3)).nextInt(100);
        }

        @Test
        void onStart_shouldBeginWithTheYoungest_andEndAsManyAsTheSkillMay() {
            rolling(0, () -> cureOf(2).onStart(caster, target, null));

            verify(effects).stopSkillEffects(SkillFinishType.REMOVED, youngest.getSkill());
            verify(effects).stopSkillEffects(SkillFinishType.REMOVED, middle.getSkill());
            verify(effects, never()).stopSkillEffects(SkillFinishType.REMOVED, oldest.getSkill());
            verify(dice, times(2)).nextInt(100);
        }

        @ParameterizedTest(name = "a raid: {0}, dead: {1}")
        @CsvSource({"true, false", "false, true"})
        void onStart_shouldLeaveARaidAndTheDeadAlone(boolean raid, boolean dead) {
            when(target.isRaid()).thenReturn(raid);
            when(target.isDead()).thenReturn(dead);

            rolling(0, () -> cureOf(3).onStart(caster, target, null));

            verifyNoInteractions(effects);
        }

        private static DispelByCategory cureOf(int max) {
            return new DispelByCategory(
                    new StatSet(Map.of("name", "DispelByCategory")),
                    new StatSet(Map.of("slot", "debuff", "rate", 30, "max", max)));
        }

        private static BuffInfo curse() {
            final Skill skill = mock(Skill.class);
            when(skill.isDebuff()).thenReturn(true);
            when(skill.canBeDispeled()).thenReturn(true);
            final BuffInfo curse = mock(BuffInfo.class);
            when(curse.getSkill()).thenReturn(skill);
            return curse;
        }
    }

    @Nested
    class BySlotProbability {
        @BeforeEach
        void poisonTheTarget() {
            final BuffInfo poison = mock(BuffInfo.class);
            when(effects.getBuffInfoByAbnormalType(AbnormalType.POISON)).thenReturn(poison);
        }

        @ParameterizedTest(name = "a roll of {0} at a chance of 30: {1}")
        @CsvSource({"29, 1", "30, 0"})
        void onStart_shouldRollForEachTypeItNames_andEndThoseThatAreThere(int roll, int ended) {
            rolling(roll, () -> cureOf("POISON;BLEEDING").onStart(caster, target, null));

            verify(effects, times(ended)).stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.POISON);
            verify(effects, never()).stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.BLEEDING);
            verify(dice, times(2)).nextInt(100);
        }

        @ParameterizedTest(name = "a roll of {0} at a chance of 30: {1}")
        @CsvSource({"29, 1", "30, 0"})
        void onStart_shouldEndTheTransformationOfAPlayer(int roll, int ended) {
            rolling(roll, () -> cureOf("TRANSFORM").onStart(caster, target, null));

            verify(target, times(ended)).stopTransformation(true);
        }

        @Test
        void onStart_shouldCureTheDead() {
            when(target.isDead()).thenReturn(true);

            rolling(0, () -> cureOf("POISON").onStart(caster, target, null));

            verify(effects).stopSkillEffects(SkillFinishType.REMOVED, AbnormalType.POISON);
        }

        @Test
        void onStart_shouldLeaveARaidAlone() {
            when(target.isRaid()).thenReturn(true);

            rolling(0, () -> cureOf("POISON").onStart(caster, target, null));

            verifyNoInteractions(effects);
        }

        private static DispelBySlotProbability cureOf(String types) {
            return new DispelBySlotProbability(
                    new StatSet(Map.of("name", "DispelBySlotProbability")),
                    new StatSet(Map.of("dispel", types, "rate", 30)));
        }
    }

    private void rolling(int roll, Runnable body) {
        when(dice.nextInt(100)).thenReturn(roll);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(dice);
                body.run();
            }
        });
    }
}
