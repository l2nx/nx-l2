/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.stat;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.mechanics.stats.When;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class StatChangesTest {
    private static final List<Modifier> MORE_HP = List.of(Modifier.always(Stat.MAX_HP, Op.ADD, 500));

    private final Object buff = new Object();

    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    private Creature atFullHp() {
        return WorldLoopExtension.callInPass(() -> {
            final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", 1, "baseHpMax", 1_000)));
            template.setSkills(Map.of());
            template.setParameters(new StatSet());
            final Creature creature = new Attackable(template);
            creature.setSpawned(true);
            StatChanges.put(creature, buff, MORE_HP);
            creature.setCurrentHp(creature.getMaxHp());
            return creature;
        });
    }

    private static double hp(Creature creature) {
        return WorldLoopExtension.callInPass(creature::getCurrentHp);
    }

    @Nested
    class Put {
        @Test
        void put_shouldKeepTheHp_whenAnotherSourceTakesThePlaceInTheSamePass() {
            final Creature creature = atFullHp();
            final double before = hp(creature);

            WorldLoopExtension.runInPass(() -> {
                StatChanges.remove(creature, buff);
                creature.getMaxHp();
                StatChanges.put(creature, new Object(), MORE_HP);
            });

            assertThat(hp(creature)).isEqualTo(before);
        }
    }

    @Nested
    class HpChanged {
        // #372: only crossing 30 % told the client.
        @Test
        void hpChanged_shouldMarkTheStat_whenHpFallsUnderItsThreshold() {
            final Creature creature = atFullHp();
            WorldLoopExtension.runInPass(() -> {
                StatChanges.put(
                        creature,
                        new Object(),
                        List.of(new Modifier(
                                Stat.POWER_ATTACK_SPEED,
                                Op.MUL,
                                1.5,
                                new When.State(() -> creature.getCurrentHp() <= (creature.getMaxHp() * 0.6)))));
                creature.getStat().getPAtkSpd();
            });

            final boolean marked = WorldLoopExtension.callInPass(() -> {
                creature.setCurrentHp(creature.getMaxHp() * 0.5);
                return !creature.getStats().mark(List.of());
            });

            assertThat(marked).isTrue();
        }
    }

    @Nested
    class Remove {
        @Test
        void remove_shouldCutTheHpToTheLowerMaximum_whenThePassEnds() {
            final Creature creature = atFullHp();

            WorldLoopExtension.runInPass(() -> StatChanges.remove(creature, buff));

            assertThat(hp(creature)).isEqualTo(WorldLoopExtension.callInPass(() -> (double) creature.getMaxHp()));
        }
    }
}
