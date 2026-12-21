/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.ReplicationIntervals;
import app.l2nx.highfive.replication.StateChange;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StateReplicationTest {
    private static final Duration STEP = Duration.ofMillis(5);

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final List<String> sent = new ArrayList<>();
    private int hp = 100;

    private Creature creature(String name, Runnable onSend) {
        final Creature creature = mock(Creature.class);
        final ChangedState state = new ChangedState();
        when(creature.changedState()).thenReturn(state);
        doAnswer(call -> {
                    sent.add(name + call.<Set<StateChange>>getArgument(0) + hp);
                    onSend.run();
                    return null;
                })
                .when(creature)
                .sendState(any());
        return creature;
    }

    private void hit(Creature creature) {
        hp--;
        Replication.markChanged(creature, StateChange.STATUS);
    }

    @Nested
    class Interval {
        @Test
        void markChanged_shouldSendInTheSamePass_whenNothingWasSentLately() {
            final Creature creature = creature("a", () -> {});

            WorldLoopExtension.runInPass(() -> hit(creature));

            assertThat(sent).containsExactly("a[STATUS]99");
        }

        @Test
        void markChanged_shouldSendTwice_whenTenHitsFallIntoOneInterval() {
            final Creature creature = creature("a", () -> {});

            for (int i = 0; i < 10; i++) {
                WorldLoopExtension.runInPass(() -> hit(creature));
                WorldLoopExtension.passAfter(STEP);
            }

            assertThat(sent).containsExactly("a[STATUS]99", "a[STATUS]90");
        }

        @Test
        void markChanged_shouldSendTheKindsTogether() {
            final Creature creature = creature("a", () -> {});

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(creature, StateChange.OWN_STATE);
                Replication.markChanged(creature, StateChange.STATUS);
                Replication.markChanged(creature, StateChange.STATUS);
            });

            assertThat(sent).containsExactly("a[STATUS, OWN_STATE]100");
        }
    }

    @Nested
    class Wait {
        @Test
        void waitingSince_shouldCountEachIntervalAlone_whenStateAndAppearanceWaitInTurn() {
            final ChangedState state = new ChangedState();
            final ReplicationIntervals intervals =
                    new ReplicationIntervals(Duration.ofMillis(50), Duration.ofMillis(100));

            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                final List<Long> waits = new ArrayList<>();
                state.add(StateChange.STATUS, 0);
                state.add(StateChange.APPEARANCE, 0);
                state.takeDue(0, intervals);
                state.add(StateChange.APPEARANCE, 1);
                for (long now = 50; now <= 200; now += 50) {
                    state.add(StateChange.STATUS, now - 10);
                    waits.add(now - state.waitingSince(state.takeDue(now, intervals)));
                    state.add(StateChange.APPEARANCE, now + 1);
                }
                return waits;
            });

            assertThat(actual).containsExactly(10L, 99L, 10L, 99L);
        }
    }

    @Nested
    class Appearance {
        @Test
        void markChanged_shouldSendTheAppearanceLessOften() {
            final Creature creature = creature("a", () -> {});

            for (int i = 0; i < 4; i++) {
                WorldLoopExtension.runInPass(() -> {
                    hit(creature);
                    Replication.markChanged(creature, StateChange.APPEARANCE);
                });
                WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);
            }

            assertThat(sent)
                    .containsExactly(
                            "a[STATUS, APPEARANCE]99",
                            "a[STATUS]98",
                            "a[APPEARANCE]98",
                            "a[STATUS]97",
                            "a[STATUS]96",
                            "a[APPEARANCE]96");
        }
    }

    @Nested
    class PassBudget {
        @Test
        void run_shouldLeaveTheRestForTheNextPass_whenTheBudgetIsSpent(Loop world) {
            final long[] nanos = new long[1];
            final StateReplication budgeted = budgeted(() -> nanos[0]);
            final Runnable slow = () -> nanos[0] += Duration.ofMillis(6).toNanos();
            final List<Creature> creatures = List.of(creature("a", slow), creature("b", slow), creature("c", slow));

            WorldLoopExtension.runInPass(() -> {
                budgeted.install(world);
                creatures.forEach(creature -> budgeted.mark(creature, StateChange.STATUS));
            });
            assertThat(sent).containsExactly("a[STATUS]100", "b[STATUS]100");
            assertThat(world.timers(TimeBase.GAME).nextDeadline()).isEqualTo(world.getPassTime() + 1);
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(sent).containsExactly("a[STATUS]100", "b[STATUS]100", "c[STATUS]100");
        }

        @Test
        void run_shouldServeTheOthersFirst_whenACreatureStillWaitsAfterItsSend(Loop world) {
            final long[] nanos = new long[1];
            final Runnable wholeBudget = () -> nanos[0] += Duration.ofMillis(10).toNanos();
            final StateReplication budgeted = budgeted(() -> nanos[0]);
            final Creature first = creature("a", wholeBudget);
            final Creature second = creature("b", wholeBudget);
            WorldLoopExtension.runInPass(() -> {
                budgeted.install(world);
                budgeted.mark(first, StateChange.STATUS);
            });
            WorldLoopExtension.passAfter(Duration.ofMillis(20));
            WorldLoopExtension.runInPass(() -> budgeted.mark(second, StateChange.STATUS));
            WorldLoopExtension.passAfter(Duration.ofMillis(10));
            WorldLoopExtension.runInPass(() -> budgeted.mark(first, StateChange.APPEARANCE));
            sent.clear();

            WorldLoopExtension.runInPass(() -> {
                budgeted.mark(first, StateChange.STATUS);
                budgeted.mark(first, StateChange.APPEARANCE);
                budgeted.mark(second, StateChange.STATUS);
            });
            WorldLoopExtension.passAfter(Duration.ofMillis(20));
            WorldLoopExtension.passAfter(WorldLoopExtension.APPEARANCE_INTERVAL);

            assertThat(sent).containsExactly("a[STATUS]100", "b[STATUS]100");
        }

        private StateReplication budgeted(LongSupplier nanoClock) {
            return new StateReplication(
                    ReplicationProperties.builder()
                            .interval(WorldLoopExtension.REPLICATION_INTERVAL)
                            .appearanceInterval(WorldLoopExtension.APPEARANCE_INTERVAL)
                            .passBudget(Duration.ofMillis(10))
                            .build(),
                    new ReplicationMetrics(new SimpleMeterRegistry()),
                    nanoClock);
        }
    }

    @Nested
    class Order {
        @Test
        void markChanged_shouldWaitForItsInterval_whenItIsCalledFromASend() {
            final List<Creature> self = new ArrayList<>();
            final Creature creature = creature("a", () -> {
                if (sent.size() == 1) {
                    hit(self.getFirst());
                }
            });
            self.add(creature);

            WorldLoopExtension.runInPass(() -> hit(creature));
            assertThat(sent).containsExactly("a[STATUS]99");
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);

            assertThat(sent).containsExactly("a[STATUS]99", "a[STATUS]98");
        }

        @Test
        void run_shouldSendTheOthers_whenOneFails() {
            final Creature failing = creature("a", () -> {
                throw new IllegalStateException("send failed");
            });
            final Creature next = creature("b", () -> {});

            WorldLoopExtension.runInPass(() -> {
                hit(failing);
                hit(next);
            });

            assertThat(sent).containsExactly("a[STATUS]98", "b[STATUS]98");
        }
    }

    @Nested
    class WakeUp {
        @Test
        void markChanged_shouldWakeTheLoop_whenTheIntervalEnds(Loop world) {
            final Creature creature = creature("a", () -> {});
            WorldLoopExtension.runInPass(() -> hit(creature));
            final long sentAt = world.getPassTime();

            WorldLoopExtension.runInPass(() -> hit(creature));

            assertThat(world.timers(TimeBase.GAME).nextDeadline())
                    .isEqualTo(sentAt + WorldLoopExtension.REPLICATION_INTERVAL.toMillis());
        }
    }

    @Nested
    class SendStatus {
        @Test
        void sendStatus_shouldSendTheHp_beforeTheInterval() {
            final Creature creature = creature("a", () -> {});
            WorldLoopExtension.runInPass(() -> hit(creature));

            WorldLoopExtension.runInPass(() -> {
                hit(creature);
                Replication.markChanged(creature, StateChange.APPEARANCE);
                Replication.sendStatus(creature);
                sent.add("die");
            });
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);

            assertThat(sent)
                    .as("the appearance, which already shows the death, comes after it")
                    .containsExactly("a[STATUS]99", "a[STATUS]98", "die", "a[APPEARANCE]98");
        }

        @Test
        void sendStatus_shouldSendNothing_whenTheHpDidNotChange() {
            final Creature creature = creature("a", () -> {});

            WorldLoopExtension.runInPass(() -> Replication.sendStatus(creature));

            assertThat(sent).isEmpty();
        }
    }
}
