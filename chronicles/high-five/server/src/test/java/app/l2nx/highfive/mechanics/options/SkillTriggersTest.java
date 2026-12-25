/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.options;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.TestAttackable;
import app.l2nx.highfive.entity.item.enums.ItemSkillType;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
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
class SkillTriggersTest {
    private static final int ALWAYS = 100;

    private final Damageable enemy = mock(Creature.class);
    private final List<Integer> cast = new ArrayList<>();

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @ParameterizedTest(name = "critical {0}: {1}")
    @CsvSource({"false, 1", "true, 2"})
    void castWithAHit_shouldCastWhatAnswersSuchAHit(boolean critical, int expected) {
        fight(wearer -> {
            SkillTriggers.set(wearer, oneOfEachKind());
            SkillTriggers.castWithAHit(wearer, enemy, critical);
        });

        assertThat(cast).containsExactly(expected);
    }

    @ParameterizedTest(name = "magic {0}: {1}")
    @CsvSource({"false, 1", "true, 3"})
    void castWithASkill_shouldCastWhatAnswersSuchASkill(boolean magic, int expected) {
        final Skill used = mock(Skill.class);
        when(used.isMagic()).thenReturn(magic);
        when(used.isPhysical()).thenReturn(!magic);

        fight(wearer -> {
            SkillTriggers.set(wearer, oneOfEachKind());
            SkillTriggers.castWithASkill(wearer, used, enemy);
        });

        assertThat(cast).containsExactly(expected);
    }

    @Test
    void castWithAHit_shouldCastNothing_whenTheChanceIsNone() {
        fight(wearer -> {
            SkillTriggers.set(wearer, List.of(trigger(1, 0, ItemSkillType.ON_PHYSICAL_HIT)));
            SkillTriggers.castWithAHit(wearer, enemy, false);
        });

        assertThat(cast).isEmpty();
    }

    @Test
    void set_shouldTakeAwayThoseOfBefore() {
        fight(wearer -> {
            SkillTriggers.set(wearer, List.of(trigger(1, ALWAYS, ItemSkillType.ON_PHYSICAL_HIT)));
            SkillTriggers.set(wearer, List.of(trigger(4, ALWAYS, ItemSkillType.ON_PHYSICAL_HIT)));
            SkillTriggers.castWithAHit(wearer, enemy, false);
            SkillTriggers.set(wearer, List.of());
            SkillTriggers.castWithAHit(wearer, enemy, false);
        });

        assertThat(cast).containsExactly(4);
    }

    @Test
    void set_shouldKeepTheLastOfTwoWithTheSameSkill() {
        fight(wearer -> {
            SkillTriggers.set(
                    wearer,
                    List.of(
                            trigger(1, ALWAYS, ItemSkillType.ON_PHYSICAL_HIT),
                            trigger(1, 0, ItemSkillType.ON_PHYSICAL_HIT)));
            SkillTriggers.castWithAHit(wearer, enemy, false);
        });

        assertThat(cast).isEmpty();
    }

    @Test
    void castWithAHit_shouldCastTheRest_whenACastTakesTheItemsOff() {
        fight(wearer -> {
            SkillTriggers.set(
                    wearer,
                    List.of(
                            trigger(1, ALWAYS, ItemSkillType.ON_PHYSICAL_HIT),
                            trigger(4, ALWAYS, ItemSkillType.ON_PHYSICAL_HIT)));
            wearer.withEachCast = () -> SkillTriggers.set(wearer, List.of());
            SkillTriggers.castWithAHit(wearer, enemy, false);
        });

        assertThat(cast).containsExactlyInAnyOrder(1, 4);
    }

    private void fight(Consumer<Wearer> what) {
        WorldLoopExtension.runInPass(() -> what.accept(new Wearer()));
    }

    private static List<OptionSkillHolder> oneOfEachKind() {
        return List.of(
                trigger(1, ALWAYS, ItemSkillType.ON_PHYSICAL_HIT),
                trigger(2, ALWAYS, ItemSkillType.ON_NORMAL_ATTACK_CRITICAL_HIT),
                trigger(3, ALWAYS, ItemSkillType.ON_MAGIC_SKILL_CAST));
    }

    private static OptionSkillHolder trigger(int skillId, double chance, ItemSkillType type) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        return new OptionSkillHolder(skill, chance, type);
    }

    private final class Wearer extends TestAttackable {
        private Runnable withEachCast = () -> {};

        @Override
        public void makeTriggerCast(Skill skill, Damageable target) {
            assertThat(target).isSameAs(enemy);
            cast.add(skill.getId());
            withEachCast.run();
        }
    }
}
