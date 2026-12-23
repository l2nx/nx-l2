/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.DamageEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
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
            skill.addEffect(EffectScope.GENERAL, new DamageEffect(null, null, named("damage"), null) {
                @Override
                protected void hurt(Creature effector, Damageable effected, Skill skill) {
                    actual.add(getName());
                }
            });
            skill.addEffect(EffectScope.GENERAL, new AbstractEffect(null, null, named("other"), null) {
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

    // A real skill: its constructor reads the skill trees, which load from the datapack in the working directory.
    private static Skill skill() {
        return new Skill(new StatSet(Map.of("skill_id", 1_000, "level", 1, "operateType", SkillOperateType.A1)));
    }

    private static final class TypedEffect extends AbstractEffect {
        private final EffectType type;

        TypedEffect(EffectType type) {
            super(null, null, new StatSet(Map.of("name", "typed")), null);
            this.type = type;
        }

        @Override
        public EffectType getEffectType() {
            return type;
        }
    }
}
