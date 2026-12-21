/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import static app.l2nx.engine.core.loop.TestLoops.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.loop.inbox.FakeInput;
import app.l2nx.engine.core.loop.inbox.FakeInput.Operation;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class LoopInputTest {
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final Loop loop = TestLoops.loop("test", TestLoops.clock(), registry);
    private final List<String> log = new ArrayList<>();

    private static List<String> items(String label, int from, int to) {
        return IntStream.range(from, to).mapToObj(i -> label + i).toList();
    }

    @Nested
    class RunPass {
        @Test
        void runPass_shouldTakeAtMostPacketsPerPassFromEachSourceRoundRobin() {
            final FakeInput flooding = new FakeInput("A", log);
            final FakeInput quiet = new FakeInput("B", log);
            flooding.push(loop, 40);
            quiet.push(loop, 3);

            loop.runPass(T0);
            final List<String> first = new ArrayList<>(items("A", 0, 16));
            first.addAll(items("B", 0, 3));
            assertThat(log).containsExactlyElementsOf(first);

            loop.runPass(T0 + 5);
            assertThat(log.subList(19, log.size())).containsExactlyElementsOf(items("A", 16, 32));

            loop.runPass(T0 + 10);
            assertThat(log.subList(35, log.size())).containsExactlyElementsOf(items("A", 32, 40));
            assertThat(flooding.isSignalled()).isFalse();
            assertThat(quiet.isSignalled()).isFalse();
            assertThat(loop.nextPassAt(loop.getPassTime())).isEqualTo(Long.MAX_VALUE);
            assertThat(registry.get("l2nx.engine.pass.items")
                            .tags("loop", "test", "kind", "input")
                            .summary()
                            .totalAmount())
                    .isEqualTo(43.0);
        }

        @Test
        void runPass_shouldKeepInput_whenItArrivesWhileTheSignalIsCleared() {
            final FakeInput source = new FakeInput("A", log);
            source.push(loop, 1);
            source.onClear = () -> {
                source.onClear = () -> {};
                source.push(loop, 1);
            };

            loop.runPass(T0);
            assertThat(log).containsExactly("A0");
            assertThat(source.isSignalled()).isTrue();

            loop.runPass(T0 + 5);
            assertThat(log).containsExactly("A0", "A1");
        }
    }

    /** The mock clock moves only when a timer spends its cost, so arrivals are exact offsets from the pass start. */
    @Nested
    class ArrivalOrder {
        private final MockClock monotonic = new MockClock();
        // With the real deadline budget, spent on a clock the test moves.
        private final Loop timed = new Loop(
                "timed",
                TestLoops.clock(),
                TestLoops.SEED,
                EngineProperties.defaults(),
                new SimpleMeterRegistry(SimpleConfig.DEFAULT, monotonic));

        private void arrive(FakeInput source, long millisAfterPassStart) {
            source.arrival = monotonic.monotonicTime() + TimeUnit.MILLISECONDS.toNanos(millisAfterPassStart);
            source.push(timed, 1);
        }

        private void timer(long deadline, String name, Duration cost) {
            timed.timers(TimeBase.GAME)
                    .schedule(
                            deadline,
                            TimerSpec.builder()
                                    .handler((l, entry) -> {
                                        monotonic.add(cost);
                                        log.add(name);
                                    })
                                    .build());
        }

        @Test
        void runPass_shouldRunInputOfAllSourcesInArrivalOrder() {
            final FakeInput first = new FakeInput("A", log);
            final FakeInput second = new FakeInput("B", log);
            arrive(first, -4);
            arrive(first, -1);
            arrive(second, -3);
            arrive(second, -2);

            timed.runPass(T0);

            assertThat(log).containsExactly("A0", "B0", "B1", "A1");
        }

        @Test
        void runPass_shouldFireTimersDueBeforeAnInputArrivedAheadOfIt() {
            final FakeInput source = new FakeInput("A", log);
            timer(T0 + 10, "stun ends", Duration.ZERO);
            arrive(source, -6);
            arrive(source, -2);

            timed.runPass(T0 + 14);

            assertThat(log).containsExactly("A0", "stun ends", "A1");
        }

        @Test
        void runPass_shouldFireNoTimerAheadOfItsDeadline_whenInputArrivesDuringThePass() {
            final FakeInput source = new FakeInput("A", log);
            timer(T0 + 1, "timer", Duration.ZERO);
            arrive(source, 3);

            timed.runPass(T0);

            assertThat(log).containsExactly("A0");
        }

        @Test
        void runPass_shouldRunInputWithoutWaitingForTimers_whenTheDeadlineBudgetIsSpent() {
            final Duration budget = EngineProperties.defaults().deadlineBudget();
            final FakeInput source = new FakeInput("A", log);
            timer(T0 + 1, "first", budget);
            timer(T0 + 2, "second", budget);
            timer(T0 + 3, "third", budget);
            arrive(source, 0);
            arrive(source, 0);

            timed.runPass(T0 + 10);

            assertThat(log).containsExactly("first", "A0", "A1", "second");
        }
    }

    @Nested
    class FailingInput {
        private double inboxFailures() {
            return registry.get("l2nx.engine.failures")
                    .tags("loop", "test", "phase", "inbox")
                    .counter()
                    .count();
        }

        @Test
        void runPass_shouldReportAFailingItemOnceAndNeverRetryIt() {
            final FakeInput source = new FakeInput("A", log);
            source.fail("A1");
            source.push(loop, 3);

            loop.runPass(T0);
            loop.runPass(T0 + 5);
            loop.runPass(T0 + 10);

            assertThat(source.runs("A1")).isEqualTo(1);
            assertThat(inboxFailures()).isEqualTo(1.0);
        }

        @ParameterizedTest
        @ValueSource(classes = {StackOverflowError.class, NoClassDefFoundError.class})
        void runPass_shouldCostOnlyTheTask_whenAnErrorLeavesTheJvmWhole(Class<? extends Error> type) throws Exception {
            final Error error = type.getConstructor().newInstance();
            loop.execute(() -> {
                throw error;
            });
            loop.schedule(
                    () -> {
                        throw error;
                    },
                    0,
                    TimeUnit.MILLISECONDS);
            loop.execute(() -> log.add("next"));

            loop.runPass(T0);
            loop.runPass(T0 + 5);

            assertThat(log).containsExactly("next");
            assertThat(inboxFailures()).isEqualTo(1.0);
        }

        @ParameterizedTest
        @ValueSource(classes = {OutOfMemoryError.class, AssertionError.class})
        void runPass_shouldThrow_whenAnErrorLeavesTheJvmOrTheStateInDoubt(Class<? extends Error> type)
                throws Exception {
            final Error error = type.getConstructor().newInstance();
            loop.execute(() -> {
                throw error;
            });

            assertThatThrownBy(() -> loop.runPass(T0)).isSameAs(error);
        }

        @Test
        void runPass_shouldRunTheRestOfTheBatchInTheSamePass_whenAnItemFails() {
            final FakeInput source = new FakeInput("A", log);
            final FakeInput other = new FakeInput("B", log);
            source.fail("A1");
            source.push(loop, 3);
            other.push(loop, 1);

            loop.runPass(T0);

            assertThat(log).containsExactly("A0", "A2", "B0");
        }

        @Test
        void nextPassAt_shouldBeIdle_whenTheLastItemFailed() {
            final FakeInput source = new FakeInput("A", log);
            source.fail("A1");
            source.push(loop, 2);

            loop.runPass(T0);

            assertThat(source.hasInput()).isFalse();
            assertThat(source.isSignalled()).isFalse();
            assertThat(loop.nextPassAt(loop.getPassTime())).isEqualTo(Long.MAX_VALUE);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("brokenSources")
        void runPass_shouldFinishThePassAndDropTheSourceUntilItSignalsAgain_whenTheSourceThrows(
                String operation, Consumer<FakeInput> breakage) {
            final FakeInput broken = new FakeInput("A", log);
            final FakeInput other = new FakeInput("B", log);
            broken.push(loop, 2);
            other.push(loop, 1);
            loop.addHook(PassPhase.SIDE_EFFECTS, (l, now) -> log.add("hook"));
            breakage.accept(broken);

            loop.runPass(T0);
            broken.broken.clear();

            assertThat(log).endsWith("B0", "hook");
            assertThat(inboxFailures()).isEqualTo(1.0);
            assertThat(broken.isSignalled()).isFalse();
            assertThat(loop.nextPassAt(loop.getPassTime())).isEqualTo(Long.MAX_VALUE);

            broken.push(loop, 1);
            loop.runPass(T0 + 5);

            assertThat(log).contains("A2");
            assertThat(broken.hasInput()).isFalse();
        }

        static Stream<Arguments> brokenSources() {
            return Stream.of(
                    broken("poll", source -> source.broken.add(Operation.POLL)),
                    broken("hasInput", source -> source.broken.add(Operation.HAS_INPUT)),
                    broken(
                            "trySignal",
                            source -> source.onClear = () -> {
                                source.onClear = () -> {};
                                source.enqueue(1);
                                source.broken.add(Operation.TRY_SIGNAL);
                            }));
        }

        private static Arguments broken(String operation, Consumer<FakeInput> breakage) {
            return Arguments.of(operation, breakage);
        }

        @Test
        void runPass_shouldFinishThePass_whenClearingTheSignalThrows() {
            final FakeInput broken = new FakeInput("A", log);
            final FakeInput other = new FakeInput("B", log);
            broken.push(loop, 1);
            other.push(loop, 1);
            loop.addHook(PassPhase.SIDE_EFFECTS, (l, now) -> log.add("hook"));
            broken.broken.add(Operation.CLEAR_SIGNAL);

            loop.runPass(T0);

            assertThat(log).containsExactly("A0", "B0", "hook");
            assertThat(inboxFailures()).isEqualTo(2.0);
        }
    }

    @Nested
    class Signal {
        @Test
        void signal_shouldScheduleAPassAgain_whenTheSourceWasDrainedEmpty() {
            final FakeInput source = new FakeInput("A", log);
            source.push(loop, 1);
            loop.runPass(T0);

            source.push(loop, 1);
            assertThat(loop.nextPassAt(loop.getPassTime())).isEqualTo(T0 + 5);
            loop.runPass(T0 + 5);

            assertThat(log).containsExactly("A0", "A1");
        }
    }
}
