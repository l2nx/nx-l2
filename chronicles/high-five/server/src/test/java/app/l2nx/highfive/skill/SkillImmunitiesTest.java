/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.TestAttackable;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SkillImmunitiesTest {
    private static final int SKILL = 6662;

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Test
    void isImmune_shouldBeTrue_onlyForTheSkillAndItsLevel() {
        final List<Boolean> actual = ask(creature -> {
            SkillImmunities.add(creature, skill(SKILL, 2));
            return List.of(
                    SkillImmunities.isImmune(creature, SKILL, 2),
                    SkillImmunities.isImmune(creature, SKILL, 1),
                    SkillImmunities.isImmune(creature, SKILL + 1, 2));
        });

        assertThat(actual).containsExactly(true, false, false);
    }

    @Test
    void isImmune_shouldBeTrue_forEveryLevel_whenTheEffectNamesNone() {
        final List<Boolean> actual = ask(creature -> {
            SkillImmunities.add(creature, new SkillHolder(SKILL, 0));
            return List.of(SkillImmunities.isImmune(creature, SKILL, 1), SkillImmunities.isImmune(creature, SKILL, 2));
        });

        assertThat(actual).containsExactly(true, true);
    }

    @Test
    void remove_shouldEndTheImmunity_onlyWithTheLastOfThoseWhoGaveIt() {
        final List<Boolean> actual = ask(creature -> {
            SkillImmunities.add(creature, skill(SKILL, 1));
            SkillImmunities.add(creature, skill(SKILL, 1));
            SkillImmunities.remove(creature, skill(SKILL, 1));
            final boolean afterTheFirst = SkillImmunities.isImmune(creature, SKILL, 1);
            SkillImmunities.remove(creature, skill(SKILL, 1));
            final boolean afterTheSecond = SkillImmunities.isImmune(creature, SKILL, 1);
            SkillImmunities.remove(creature, skill(SKILL, 1));
            return List.of(afterTheFirst, afterTheSecond);
        });

        assertThat(actual).containsExactly(true, false);
    }

    private static List<Boolean> ask(Function<Creature, List<Boolean>> what) {
        return WorldLoopExtension.callInPass(() -> what.apply(new TestAttackable()));
    }

    private static SkillHolder skill(int id, int level) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        when(skill.getLevel()).thenReturn(level);
        return new SkillHolder(skill);
    }
}
