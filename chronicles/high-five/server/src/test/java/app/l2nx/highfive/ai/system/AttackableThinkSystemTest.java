/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AttackableThinkSystemTest {
    private static final Duration CADENCE = Duration.ofSeconds(1);
    private static final int SLICES = 20;
    private static final int FIRST_ID = 0x1000_0007;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final AttackableThinkSystem system = new AttackableThinkSystem();

    @BeforeEach
    void installTheSystem(Loop world) {
        WorldLoopExtension.runInPass(() -> system.install(world, CADENCE));
    }

    @Nested
    class Run {
        @Test
        void run_shouldThinkEveryAttackableOncePerCadence() {
            final CreatureAI first = mock(CreatureAI.class);
            final CreatureAI second = mock(CreatureAI.class);
            add(attackable(first), attackable(second));

            cadence();

            final InOrder order = inOrder(first, second);
            order.verify(first).notifyActionThink();
            order.verify(second).notifyActionThink();
        }

        @Test
        void run_shouldSpreadTheThinksEvenlyOverTheCadence() {
            final int[] thinks = new int[1];
            for (int i = 0; i < 100; i++) {
                final CreatureAI ai = mock(CreatureAI.class);
                doAnswer(invocation -> thinks[0]++).when(ai).notifyActionThink();
                final Attackable attackable = attackable(ai);
                when(attackable.getObjectId()).thenReturn(FIRST_ID + i);
                add(attackable);
            }

            final List<Integer> perRun = new ArrayList<>();
            for (int i = 0; i < SLICES; i++) {
                final int before = thinks[0];
                WorldLoopExtension.passAfter(AttackableThinkSystem.SLICE);
                perRun.add(thinks[0] - before);
            }

            assertThat(perRun).hasSize(SLICES).containsOnly(100 / SLICES);
        }

        @Test
        void run_shouldLetEveryoneThink_whenTheLoopSkipsRuns() {
            final CreatureAI first = mock(CreatureAI.class);
            final CreatureAI second = mock(CreatureAI.class);
            final Attackable late = attackable(second);
            when(late.getObjectId()).thenReturn(1);
            add(attackable(first), late);

            // Late by two runs each time, so the clock alone would keep missing the same slices.
            for (int i = 0; i < SLICES; i++) {
                WorldLoopExtension.passAfter(AttackableThinkSystem.SLICE.multipliedBy(2));
            }

            verify(first).notifyActionThink();
            verify(second).notifyActionThink();
        }

        @Test
        void run_shouldSkipAnAttackable_whenAnEarlierThinkRemovedIt() {
            final CreatureAI removed = mock(CreatureAI.class);
            final Attackable victim = attackable(removed);
            final CreatureAI killer = mock(CreatureAI.class);
            doAnswer(invocation -> {
                        system.remove(victim);
                        return null;
                    })
                    .when(killer)
                    .notifyActionThink();
            add(attackable(killer), victim);

            cadence();

            verify(removed, never()).notifyActionThink();
        }

        @Test
        void run_shouldThinkTheOthers_whenOneThinkThrows() {
            final CreatureAI failing = mock(CreatureAI.class);
            doThrow(new IllegalStateException("think failed")).when(failing).notifyActionThink();
            final CreatureAI next = mock(CreatureAI.class);
            add(attackable(failing), attackable(next));

            cadence();
            cadence();

            verify(failing, times(2)).notifyActionThink();
            verify(next, times(2)).notifyActionThink();
        }

        @Test
        void run_shouldDropAnAttackable_whenItHasNoAI() {
            final CreatureAI ai = mock(CreatureAI.class);
            final Attackable attackable = attackable(ai);
            add(attackable);
            when(attackable.hasAI()).thenReturn(false);
            cadence();

            when(attackable.hasAI()).thenReturn(true);
            cadence();

            verify(ai, never()).notifyActionThink();
        }
    }

    @Nested
    class Add {
        @Test
        void add_shouldThinkAnAttackableOnce_whenAddedTwice() {
            final CreatureAI ai = mock(CreatureAI.class);
            final Attackable attackable = attackable(ai);
            add(attackable, attackable);

            cadence();

            verify(ai).notifyActionThink();
        }
    }

    @Nested
    class Install {
        @Test
        void install_shouldForgetTheAttackablesOfThePreviousWorld() {
            final CreatureAI stale = mock(CreatureAI.class);
            final CreatureAI fresh = mock(CreatureAI.class);
            add(attackable(stale));
            final SimpleMeterRegistry registry = new SimpleMeterRegistry();
            final Loop restarted = new Loop(
                    "restarted",
                    new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC),
                    WorldLoopExtension.SEED,
                    EngineProperties.defaults(),
                    registry);

            WorldLoopExtension.runInPass(() -> system.install(restarted, CADENCE));
            add(attackable(fresh));
            cadence();

            assertThat(registry.find("l2nx.engine.system")
                            .tags("system", AttackableThinkSystem.SYSTEM)
                            .timer())
                    .isNotNull();
            verify(stale, never()).notifyActionThink();
            verify(fresh).notifyActionThink();
        }
    }

    private static void cadence() {
        for (int i = 0; i < SLICES; i++) {
            WorldLoopExtension.passAfter(AttackableThinkSystem.SLICE);
        }
    }

    private void add(Attackable... attackables) {
        WorldLoopExtension.runInPass(() -> {
            for (Attackable attackable : attackables) {
                system.add(attackable);
            }
        });
    }

    private static Attackable attackable(CreatureAI ai) {
        final Attackable attackable = mock(Attackable.class);
        when(attackable.hasAI()).thenReturn(true);
        when(attackable.getAI()).thenReturn(ai);
        return attackable;
    }
}
