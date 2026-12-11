/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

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
