/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Defender;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.DamageEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SKILL_TIMES")
class SkillTest {
    @Nested
    class HasEffectType {
        @Test
        void hasEffectType_shouldSeeAnEffectAddedAfterAnEarlierQuery() {
            final Skill skill = skill();
            skill.hasEffectType(EffectType.BUFF);

            skill.addEffect(EffectScope.GENERAL, new TypedEffect(EffectType.BUFF));

            assertThat(skill.hasEffectType(EffectType.DEBUFF, EffectType.BUFF)).isTrue();
        }

        @Test
        void hasEffectType_shouldSkipAnEffectTheLoaderCouldNotCreate() {
            final Skill skill = skill();

            skill.addEffect(EffectScope.GENERAL, null);
            skill.addEffect(EffectScope.SELF, new TypedEffect(EffectType.HEAL));

            assertThat(skill.hasEffectType(EffectType.HEAL)).isTrue();
            assertThat(skill.hasEffectType(EffectType.BUFF)).isFalse();
        }
    }

    @Nested
    class ApplyEffectScope {
        @ParameterizedTest
        @CsvSource({"false, 'damage,other'", "true, other"})
        void applyEffectScope_shouldStartNoDamage_whenTheEffectorHasDied(boolean dead, String started) {
            final Creature effector = mock(Creature.class);
            when(effector.isAlikeDead()).thenReturn(dead);
            final Skill skill = skill();
            final List<String> actual = new ArrayList<>();
            skill.addEffect(EffectScope.GENERAL, new DamageEffect(named("damage"), null) {
                @Override
                protected void hurt(Creature effector, Damageable effected, Skill skill) {
                    actual.add(getName());
                }
            });
            skill.addEffect(EffectScope.GENERAL, new AbstractEffect(named("other"), null) {
                @Override
                public boolean isInstant() {
                    return true;
                }

                @Override
                public void onStart(Creature effector, Creature effected, Skill skill) {
                    actual.add(getName());
                }
            });

            WorldLoopExtension.runInPass(() -> skill.applyEffectScope(
                    EffectScope.GENERAL, new BuffInfo(effector, mock(Creature.class), skill), true, false));

            assertThat(actual).containsExactly(started.split(","));
        }

        private static StatSet named(String name) {
            return new StatSet(Map.of("name", name));
        }
    }

    @Nested
    class CheckForAreaOffensiveSkills {
        @ParameterizedTest(name = "effect point {0}, spared {1}: reached {2}")
        @CsvSource({"-100, true, false", "-100, false, true", "100, true, true", "100, false, true"})
        void checkForAreaOffensiveSkills_shouldLeaveOutWhomTheGuardSpares_whenTheSkillDoesHarm(
                int effectPoint, boolean spared, boolean reached) {
            final Player player = mock(Player.class);
            when(player.controller()).thenReturn(player);
            final Summon summon = mock(Summon.class);
            when(summon.controller()).thenReturn(player);
            final Defender guard = mock(Defender.class);
            when(guard.spares(player)).thenReturn(spared);
            final Skill skill = new Skill(new StatSet(Map.of(
                    "skill_id",
                    1_000,
                    "level",
                    1,
                    "operateType",
                    SkillOperateType.A1,
                    "targetType",
                    TargetType.AREA,
                    "effectPoint",
                    effectPoint)));

            assertThat(isReached(guard, player, skill)).as("the player").isEqualTo(reached);
            assertThat(isReached(guard, summon, skill)).as("the summon").isEqualTo(reached);
        }

        private static boolean isReached(Defender guard, Creature target, Skill skill) {
            try (MockedStatic<Geo> geo = mockStatic(Geo.class)) {
                geo.when(() -> Geo.canSee(guard, target)).thenReturn(true);
                return WorldLoopExtension.callInPass(
                        () -> Skill.checkForAreaOffensiveSkills(guard, target, skill, false));
            }
        }
    }

    @Nested
    class Times {
        @ParameterizedTest(name = "level {0}: {1} seconds")
        @CsvSource({"1, 3660", "101, 3780", "141, 3660"})
        void duration_shouldBeThatOfTheSetting_andLongerWhereTheSkillIsEnchanted(int level, int expected) {
            try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.SKILL_TIMES, "durations.264=61m")) {
                assertThat(timed(264, level).getAbnormalTime()).isEqualTo(expected);
            }
        }

        @Test
        void times_shouldBeThoseOfTheData_forASkillTheSettingDoesNotName() {
            try (ChangedSetting<?> _ =
                    ChangedSetting.of(GameSettings.SKILL_TIMES, "durations.264=61m", "cooldowns.264=10s")) {
                assertThat(timed(265, 1).getAbnormalTime()).isEqualTo(120);
                assertThat(timed(265, 1).getReuseDelay()).isEqualTo(4_000);
                assertThat(timed(264, 1).getReuseDelay()).isEqualTo(10_000);
            }
        }

        private static Skill timed(int id, int level) {
            return new Skill(new StatSet(Map.of(
                    "skill_id",
                    id,
                    "level",
                    level,
                    "operateType",
                    SkillOperateType.A2,
                    "abnormalTime",
                    120,
                    "reuseDelay",
                    4_000)));
        }
    }

    private static Skill skill() {
        return new Skill(new StatSet(Map.of("skill_id", 1_000, "level", 1, "operateType", SkillOperateType.A1)));
    }

    private static final class TypedEffect extends AbstractEffect {
        private final EffectType type;

        TypedEffect(EffectType type) {
            super(new StatSet(Map.of("name", "typed")), null);
            this.type = type;
        }

        @Override
        public EffectType getEffectType() {
            return type;
        }
    }
}
