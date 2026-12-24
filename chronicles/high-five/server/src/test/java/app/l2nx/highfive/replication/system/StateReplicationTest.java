/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.StateSender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.BeforeEach;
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
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private int hp = 100;

    private final Map<Creature, Runnable> onSend = new IdentityHashMap<>();
    private long nanos;
    private int parts = 1;

    @BeforeEach
    void install(Loop world) {
        final StateReplication replication = new StateReplication(
                ReplicationProperties.builder()
                        .interval(WorldLoopExtension.REPLICATION_INTERVAL)
                        .movementInterval(WorldLoopExtension.MOVEMENT_INTERVAL)
                        .appearanceInterval(WorldLoopExtension.APPEARANCE_INTERVAL)
                        .passBudget(Duration.ofMillis(10))
                        .build(),
                new ReplicationMetrics(meters),
                () -> nanos,
                new StateSender() {
                    @Override
                    public void send(Damageable creature, Set<StateChange> changes) {
                        StateReplicationTest.this.send(creature, changes);
                    }

                    @Override
                    public BooleanSupplier relationsOf(Damageable viewer) {
                        final int[] left = {parts};
                        return () -> {
                            send(viewer, Set.of(StateChange.RELATIONS));
                            return --left[0] > 0;
                        };
                    }
                });
        WorldLoopExtension.runInPass(() -> replication.install(world));
        Replication.swap(replication);
    }

    private void send(Damageable creature, Set<StateChange> changes) {
        sent.add(creature.getName() + changes + hp);
        onSend.get(creature).run();
    }

    private Creature creature(String name, Runnable onSend) {
        final Creature creature = mock(Creature.class);
        when(creature.getName()).thenReturn(name);
        for (ReplicationLane lane : ReplicationLane.values()) {
            final ChangedState state = new ChangedState();
            when(creature.changedState(lane)).thenReturn(state);
        }
        this.onSend.put(creature, onSend);
        return creature;
    }

    private void takes(Duration duration) {
        nanos += duration.toNanos();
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
        void forget_shouldSendNothingOfTheCreature_andLeaveTheOthers() {
            final Creature gone = creature("gone", () -> {});
            final Creature other = creature("other", () -> {});

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(gone, StateChange.STATUS);
                Replication.markChanged(gone, StateChange.APPEARANCE);
                Replication.markChanged(other, StateChange.STATUS);
                Replication.forget(gone);
            });

            assertThat(sent).containsExactly("other[STATUS]100");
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
        void wait_shouldBeTheTimeSinceTheMark_whenStateAndAppearanceChangeInTurn() {
            final Creature creature = creature("a", () -> {});
            WorldLoopExtension.runInPass(() -> hit(creature));

            for (int i = 0; i < 6; i++) {
                WorldLoopExtension.runInPass(() -> hit(creature));
                WorldLoopExtension.passAfter(Duration.ofMillis(25));
                WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.APPEARANCE));
                WorldLoopExtension.passAfter(Duration.ofMillis(25));
            }

            assertThat(longest(ReplicationLane.FEW)).isEqualTo(50);
            assertThat(longest(ReplicationLane.VIEWERS)).isEqualTo(100);
        }

        private double longest(ReplicationLane lane) {
            return meters.get("l2nx.replication.wait")
                    .tag("lane", lane.name().toLowerCase(Locale.ROOT))
                    .timer()
                    .max(TimeUnit.MILLISECONDS);
        }
    }

    @Nested
    class Relations {
        @Test
        void markChanged_shouldTellTwentyPlayersInAnInterval_howeverManyPassesItHas() {
            mark(50, () -> {});
            final int first = sent.size();
            WorldLoopExtension.passAfter(STEP);
            final int beforeTheInterval = sent.size();
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);
            final int second = sent.size();
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);

            assertThat(List.of(first, beforeTheInterval, second, sent.size())).containsExactly(20, 20, 40, 50);
        }

        @Test
        void markChanged_shouldRestForTheInterval_alsoWhenTheBudgetIsSpentFirst() {
            mark(50, () -> takes(Duration.ofMillis(5)));
            final int first = sent.size();
            WorldLoopExtension.passAfter(STEP);

            assertThat(first).isEqualTo(2);
            assertThat(sent).hasSize(2);
        }

        @Test
        void markChanged_shouldGoOnWithTheSamePlayer_whenAPassHasNoTimeForAllItsParts() {
            parts = 3;
            mark(2, () -> takes(Duration.ofMillis(5)));
            final List<String> first = List.copyOf(sent);
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);
            final List<String> second = List.copyOf(sent);
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);

            assertThat(first).containsOnly("p0[RELATIONS]100").hasSize(2);
            assertThat(second.subList(2, 4)).containsExactly("p0[RELATIONS]100", "p1[RELATIONS]100");
            assertThat(sent.subList(4, sent.size())).containsExactly("p1[RELATIONS]100", "p1[RELATIONS]100");
        }

        /** {@code RelationUpdates.tellViewersIfChanged} passes over whoever is marked. */
        @Test
        void markChanged_shouldLeaveNoMark_onAPlayerToldInParts() {
            parts = 3;
            final List<Boolean> marked = new ArrayList<>();
            final List<Creature> told = new ArrayList<>();
            told.add(creature("a", () -> {
                takes(Duration.ofMillis(10));
                marked.add(
                        !told.getFirst().changedState(ReplicationLane.RELATIONS).isEmpty());
            }));

            WorldLoopExtension.runInPass(() -> Replication.markChanged(told.getFirst(), StateChange.RELATIONS));

            assertThat(marked).containsExactly(false);
        }

        @Test
        void markChanged_shouldTellAllPartsAgain_whenThePlayerIsMarkedBetweenTwo() {
            parts = 3;
            final Creature creature = creature("a", () -> takes(Duration.ofMillis(10)));
            WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.RELATIONS));

            WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.RELATIONS));
            for (int i = 0; i < 6; i++) {
                WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);
            }

            assertThat(sent).hasSize(6);
        }

        @Test
        void markChanged_shouldFinishTheLastPlayer_whenNobodyElseWaits() {
            parts = 3;
            mark(1, () -> takes(Duration.ofMillis(10)));
            final int first = sent.size();
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);
            WorldLoopExtension.passAfter(WorldLoopExtension.REPLICATION_INTERVAL);

            assertThat(first).isEqualTo(1);
            assertThat(sent).hasSize(3);
        }

        private void mark(int players, Runnable onSend) {
            WorldLoopExtension.runInPass(() -> {
                for (int i = 0; i < players; i++) {
                    Replication.markChanged(creature("p" + i, onSend), StateChange.RELATIONS);
                }
            });
        }

        @Test
        void markChanged_shouldNotHoldTheHpOfAnybody() {
            final Creature creature = creature("a", () -> {});

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(creature, StateChange.RELATIONS);
                hit(creature);
            });

            assertThat(sent).containsExactly("a[STATUS]99", "a[RELATIONS]99");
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
                            "a[STATUS]99",
                            "a[APPEARANCE]99",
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
            final Runnable slow = () -> takes(Duration.ofMillis(6));
            final List<Creature> creatures = List.of(creature("a", slow), creature("b", slow), creature("c", slow));

            WorldLoopExtension.runInPass(
                    () -> creatures.forEach(creature -> Replication.markChanged(creature, StateChange.STATUS)));
            assertThat(sent).containsExactly("a[STATUS]100", "b[STATUS]100");
            assertThat(world.timers(TimeBase.GAME).nextDeadline()).isEqualTo(world.getPassTime() + 1);
            WorldLoopExtension.passAfter(Duration.ofMillis(1));

            assertThat(sent).containsExactly("a[STATUS]100", "b[STATUS]100", "c[STATUS]100");
        }

        @Test
        void run_shouldSendTheHpFirst_whenAppearancesFillTheBudget() {
            final Runnable wholeBudget = () -> takes(Duration.ofMillis(10));
            final Creature first = creature("a", wholeBudget);
            final Creature second = creature("b", wholeBudget);
            final Creature hit = creature("c", () -> {});

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(first, StateChange.APPEARANCE);
                Replication.markChanged(second, StateChange.APPEARANCE);
                Replication.markChanged(hit, StateChange.STATUS);
            });

            assertThat(sent).containsExactly("c[STATUS]100", "a[APPEARANCE]100");
        }

        @Test
        void run_shouldSendOneAppearance_whenTheHpSpentTheBudget() {
            final Creature hit = creature("a", () -> takes(Duration.ofMillis(10)));
            final Creature other = creature("b", () -> {});

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(other, StateChange.APPEARANCE);
                Replication.markChanged(hit, StateChange.STATUS);
            });

            assertThat(sent).containsExactly("a[STATUS]100", "b[APPEARANCE]100");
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
        void run_shouldWakeTheLoop_whenAnAppearanceMarksTheHpOfAnother(Loop world) {
            final Creature other = creature("b", () -> {});
            final Creature creature = creature("a", () -> hit(other));

            WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.APPEARANCE));

            assertThat(world.timers(TimeBase.GAME).nextDeadline())
                    .isEqualTo(world.getPassTime() + WorldLoopExtension.REPLICATION_INTERVAL.toMillis());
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
        void sendStatus_shouldSendTheAppearance_whenTheCreatureIsADoor() {
            final Creature door = creature("a", () -> {});
            when(door.isDoor()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                Replication.markChanged(door, StateChange.APPEARANCE);
                Replication.sendStatus(door);
                sent.add("die");
            });

            assertThat(sent).containsExactly("a[APPEARANCE]100", "die");
        }

        @Test
        void sendStatus_shouldSendNothing_whenTheHpDidNotChange() {
            final Creature creature = creature("a", () -> {});

            WorldLoopExtension.runInPass(() -> Replication.sendStatus(creature));

            assertThat(sent).isEmpty();
        }
    }
}
