/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import static app.l2nx.engine.core.loop.TestLoops.T0;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.timer.RecordingTimerHandler;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LoopDeadlinesTest {
    private static final Duration DEADLINE_BUDGET = EngineProperties.defaults().deadlineBudget();

    private final ManualGameClock clock = TestLoops.clock();
    private final Loop loop = TestLoops.loop(clock);
    private final RecordingTimerHandler handler = new RecordingTimerHandler();
    private final MockClock monotonic = new MockClock();
    // The only loop here with the real deadline budget, spent on a clock the test moves.
    private final Loop budgeted = new Loop(
            "budgeted",
            clock,
            TestLoops.SEED,
            EngineProperties.defaults(),
            new SimpleMeterRegistry(SimpleConfig.DEFAULT, monotonic));

    private TimerSpec slow(Duration cost, String name) {
        return TimerSpec.builder()
                .handler((l, entry) -> {
                    monotonic.add(cost);
                    handler.fired.add(name);
                })
                .build();
    }

    @Nested
    class GameDeadline {
        @Test
        void gameDeadline_shouldWakeTheLoopAndRunInTheDeadlinesPhase() {
            loop.timers(TimeBase.GAME).schedule(T0 + 20, handler.spec(1));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 20);

            loop.runPass(T0 + 20);
            assertThat(handler.fired).containsExactly("1@" + (T0 + 20));
        }
    }

    @Nested
    class WallDeadline {
        @Test
        void wallDeadline_shouldBeConvertedToGameTimeForTheWakeUp() {
            final long wallDeadline = clock.wallMillis() + 30;
            loop.timers(TimeBase.WALL).schedule(wallDeadline, handler.spec(2));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 30);

            clock.advance(Duration.ofMillis(30));
            loop.runPass(clock.gameMillis());
            assertThat(handler.fired).containsExactly("2@" + wallDeadline);
        }

        @Test
        void wallClockSetBack_shouldNeitherFireEarlyNorStrandDueEntries() {
            final long wallStart = clock.wallMillis();
            final TimerQueue wall = loop.timers(TimeBase.WALL);
            wall.schedule(wallStart + 30, handler.spec(1));
            loop.runPass(T0);

            clock.advanceWall(Duration.ofMinutes(-10));
            clock.advance(Duration.ofMillis(30));
            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 30 + 600_000);
            loop.runPass(T0 + 30);
            assertThat(handler.fired).isEmpty();

            final long setBackNow = clock.wallMillis();
            wall.schedule(setBackNow - 5, handler.spec(2));
            clock.advance(Duration.ofMillis(1));
            loop.runPass(T0 + 31);
            assertThat(handler.fired).containsExactly("2@" + (setBackNow - 5));

            clock.advanceWall(Duration.ofMinutes(10));
            loop.runPass(T0 + 31);
            assertThat(handler.fired).containsExactly("2@" + (setBackNow - 5), "1@" + (wallStart + 30));
        }

        @Test
        void wallClockSetBack_shouldWakeAtADeadlineScheduledBehindTheCursor() {
            loop.runPass(T0);
            clock.advanceWall(Duration.ofMinutes(-10));
            clock.advance(Duration.ofMillis(1));
            loop.runPass(T0 + 1);

            final long wallDeadline = clock.wallMillis() + 20;
            loop.timers(TimeBase.WALL).schedule(wallDeadline, handler.spec(1));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 21);
            clock.advance(Duration.ofMillis(20));
            loop.runPass(T0 + 21);
            assertThat(handler.fired).containsExactly("1@" + wallDeadline);
        }

        @Test
        void wallClockSetBack_shouldNotDelayADeadlineScheduledInTheNextPassInbox() {
            loop.runPass(T0);
            clock.advanceWall(Duration.ofMinutes(-10));
            clock.advance(Duration.ofMillis(1));
            final long wallDeadline = clock.wallMillis() + 20;
            loop.offer(l -> l.timers(TimeBase.WALL).schedule(wallDeadline, handler.spec(1)));

            loop.runPass(T0 + 1);
            clock.advance(Duration.ofMillis(20));
            loop.runPass(T0 + 21);

            assertThat(handler.fired).containsExactly("1@" + wallDeadline);
        }
    }

    @Nested
    class OverBudgetLog {
        private final RecordedLogs logs = RecordedLogs.of(Loop.class);

        @AfterEach
        void release() {
            logs.close();
        }

        /** Without those of the loops that other tests run at the same time. */
        private List<String> ownMessages() {
            final String thread = Thread.currentThread().getName();
            return logs.events().stream()
                    .filter(event -> event.getThreadName().equals(thread))
                    .map(ILoggingEvent::getFormattedMessage)
                    .toList();
        }

        private record HeavyTask(MockClock clock, Duration cost, String text) implements Runnable {
            @Override
            public void run() {
                clock.add(cost);
            }
        }

        @Test
        void overBudgetPass_shouldNameTheClassOfItsSlowestTaskAndNothingItHolds() {
            final Duration budget = EngineProperties.defaults().passBudget();
            budgeted.offer(l -> monotonic.add(budget.dividedBy(10)));
            budgeted.execute(new HeavyTask(monotonic, budget, "what a player wrote"));

            budgeted.runPass(T0);

            assertThat(ownMessages())
                    .anySatisfy(message ->
                            assertThat(message).endsWith("slowest task 50.00 ms: " + HeavyTask.class.getName()));
        }

        /** The time of the systems is no task's: without their names a pass they hold up would blame a short task. */
        @Test
        void overBudgetPass_shouldNameItsSlowestSystem() {
            final Duration budget = EngineProperties.defaults().passBudget();
            final Duration cadence = Duration.ofMillis(50);
            budgeted.addSystem("quick", cadence, (l, now) -> monotonic.add(budget.dividedBy(10)));
            budgeted.addSystem("slow", cadence, (l, now) -> monotonic.add(budget));

            budgeted.runPass(T0 + cadence.toMillis());
            budgeted.execute(new HeavyTask(monotonic, budget.multipliedBy(2), "a task alone"));
            budgeted.runPass(T0 + cadence.toMillis() + 1);

            assertThat(ownMessages())
                    .satisfiesExactly(
                            systems -> assertThat(systems)
                                    .contains("slowest system 50.00 ms: slow; slowest task 0.00 ms: none"),
                            task -> assertThat(task).contains("slowest system 0.00 ms: none; slowest task 100.00 ms"));
        }

        @Test
        void overBudgetPass_shouldSayHowLateItBegan() {
            final Duration cadence = Duration.ofMillis(50);
            final HeavyTask heavy = new HeavyTask(monotonic, Duration.ofHours(1), "waits");
            budgeted.addSystem("quick", cadence, (l, now) -> {});

            budgeted.execute(heavy);
            budgeted.runPass(T0 + cadence.toMillis() - 1);
            budgeted.execute(heavy);
            budgeted.runPass(T0 + cadence.toMillis() + 41);

            assertThat(ownMessages())
                    .satisfiesExactly(
                            early -> assertThat(early).contains("; began 0 ms late;"),
                            late -> assertThat(late).contains("; began 41 ms late;"));
        }

        // The clock of the pass stands still but for the task, the one of the CPU goes on.
        @Test
        void overBudgetPass_shouldSayHowMuchOfItRanOnTheCpu() {
            final long before = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
            budgeted.execute(new HeavyTask(monotonic, Duration.ofHours(1), "waits"));

            budgeted.runPass(T0);

            final double limitMillis =
                    (ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - before) / 1_000_000.0;
            assertThat(ownMessages())
                    .filteredOn(message -> message.contains("over the"))
                    .singleElement(InstanceOfAssertFactories.STRING)
                    .satisfies(message -> {
                        final Matcher onTheCpu =
                                Pattern.compile("; on the CPU ([\\d.]+) ms;").matcher(message);
                        assertThat(onTheCpu.find()).as(message).isTrue();
                        // Two digits after the point are printed.
                        assertThat(Double.parseDouble(onTheCpu.group(1))).isBetween(0.0, limitMillis + 0.01);
                    });
        }
    }

    @Nested
    class PassMin {
        @Test
        void gameDeadline_shouldBeThePassTime_whenItFallsDueInsidePassMin() {
            loop.runPass(T0);
            loop.timers(TimeBase.GAME).schedule(T0 + 1, handler.spec(1));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 1);
        }

        @Test
        void wallDeadline_shouldBeThePassTime_whenItFallsDueInsidePassMin() {
            loop.runPass(T0);
            loop.timers(TimeBase.WALL).schedule(clock.wallMillis() + 2, handler.spec(1));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 2);
        }

        @Test
        void inputBurst_shouldRunAtMostOnePassPerPassMin() {
            loop.runPass(T0);
            final List<Long> passes = new ArrayList<>();

            for (long now = T0 + 1; now <= T0 + 20; now++) {
                clock.advance(Duration.ofMillis(1));
                for (int i = 0; i < 50; i++) {
                    loop.offer(l -> {});
                }
                if (loop.nextPassAt(now) <= now) {
                    loop.runPass(now);
                    passes.add(now - T0);
                }
            }

            assertThat(passes).containsExactly(5L, 10L, 15L, 20L);
        }

        @Test
        void dueDeadline_shouldTakeTheQueuedInputAlong_whenItFallsDueBeforeTheGate() {
            loop.runPass(T0);
            loop.offer(l -> handler.fired.add("input@" + l.getPassTime()));
            loop.timers(TimeBase.GAME).schedule(T0 + 2, handler.spec(1));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 2);
            loop.runPass(T0 + 2);

            assertThat(handler.fired).containsExactly("input@" + (T0 + 2), "1@" + (T0 + 2));
            loop.offer(l -> {});
            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 7);
        }

        @Test
        void timersOverTheDeadlineBudget_shouldRunOneMillisecondLater_afterTheInputThatWaited() {
            for (int i = 1; i <= 3; i++) {
                budgeted.timers(TimeBase.GAME).schedule(T0 + i, slow(DEADLINE_BUDGET.dividedBy(2), "slow" + i));
            }

            budgeted.runPass(T0 + 100);
            assertThat(handler.fired).containsExactly("slow1", "slow2");
            assertThat(budgeted.nextPassAt(T0 + 100)).isEqualTo(T0 + 101);

            budgeted.offer(l -> handler.fired.add("input"));
            budgeted.runPass(T0 + 101);
            assertThat(handler.fired).containsExactly("slow1", "slow2", "input", "slow3");
        }

        @Test
        void loop_shouldBeBehind_afterAPassThatFiredTimersLate() {
            for (int i = 1; i <= 3; i++) {
                budgeted.timers(TimeBase.GAME).schedule(T0 + i, slow(DEADLINE_BUDGET.dividedBy(2), "slow" + i));
            }
            final List<Boolean> behind = new ArrayList<>();
            for (int pass = 0; pass < 4; pass++) {
                budgeted.offer(l -> behind.add(l.isBehind()));
                budgeted.runPass(T0 + 100 + pass);
            }

            assertThat(behind).containsExactly(false, true, true, false);
        }

        @Test
        void passNanosLeft_shouldBeWhatThePassHasNotSpent() {
            final List<Long> left = new ArrayList<>();
            budgeted.offer(l -> monotonic.add(Duration.ofMillis(10)));
            budgeted.offer(l -> left.add(l.passNanosLeft()));

            budgeted.runPass(T0);

            assertThat(left)
                    .containsExactly(EngineProperties.defaults()
                            .passBudget()
                            .minusMillis(10)
                            .toNanos());
        }

        @Test
        void wallTimer_shouldFire_whenGameTimersSpendTheWholeDeadlineBudget() {
            budgeted.timers(TimeBase.GAME).schedule(T0 + 1, slow(DEADLINE_BUDGET, "game1"));
            budgeted.timers(TimeBase.GAME).schedule(T0 + 2, slow(DEADLINE_BUDGET, "game2"));
            budgeted.timers(TimeBase.WALL).schedule(clock.wallMillis(), slow(Duration.ZERO, "wall"));

            budgeted.runPass(T0 + 100);

            assertThat(handler.fired).containsExactly("game1", "wall");
        }

        @Test
        void queuedInput_shouldWaitOnlyForTheGate_whenTheDeadlineFallsDueAfterIt() {
            loop.runPass(T0);
            loop.offer(l -> {});
            loop.timers(TimeBase.GAME).schedule(T0 + 8, handler.spec(1));

            assertThat(loop.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 5);
        }
    }

    @Nested
    class PassRate {
        // A busy loop thread asks again right after each pass; the cap stands in for "forever" within one reading.
        private static final int CHECKS_PER_MILLISECOND = 1_000;

        @Test
        void rearmAtPassTime_shouldRunAtMostOnePassPerMillisecond() {
            final TimerSpec rearm = TimerSpec.builder()
                    .handler((l, entry) -> l.timers(TimeBase.GAME).schedule(l.getPassTime(), entry.getSpec()))
                    .build();
            loop.timers(TimeBase.GAME).schedule(T0, rearm);

            final int actual = simulate(loop, 100, () -> {});

            assertThat(actual).isEqualTo(100);
        }

        @Test
        void stuckOverdueBacklog_shouldRunAtMostOnePassPerMillisecond() {
            final TimerSpec stuck = TimerSpec.builder()
                    .handler((l, entry) -> {
                        monotonic.add(DEADLINE_BUDGET);
                        l.timers(TimeBase.GAME).schedule(entry.getDeadline(), entry.getSpec());
                    })
                    .build();
            budgeted.timers(TimeBase.GAME).schedule(T0, stuck);
            budgeted.timers(TimeBase.GAME).schedule(T0 + 1, stuck);
            clock.advance(Duration.ofMillis(100));

            final int actual = simulate(budgeted, 100, () -> {});

            assertThat(actual).isEqualTo(100);
        }

        @Test
        void denseTimersAndInputFlood_shouldRunAtMostOnePassPerMillisecond() {
            for (int i = 0; i < 10; i++) {
                loop.timers(TimeBase.GAME).schedule(T0 + 1, handler.periodic(i, 1));
            }
            final int[] input = new int[1];

            final int actual = simulate(loop, 1_000, () -> {
                for (int i = 0; i < 50; i++) {
                    loop.offer(l -> input[0]++);
                }
            });

            assertThat(actual).isLessThanOrEqualTo(1_000);
            assertThat(handler.fired).hasSize(10 * 999);
            assertThat(input[0]).isEqualTo(50 * 1_000);
        }

        @Test
        void loneFarTimer_shouldFireWithinOneMillisecondOfItsDeadline() {
            loop.runPass(T0);
            loop.timers(TimeBase.GAME).schedule(T0 + 10_000, handler.spec(1));

            final long at = loop.nextPassAt(clock.gameMillis());
            clock.advance(Duration.ofMillis(at - T0));
            loop.runPass(clock.gameMillis());

            assertThat(at).isEqualTo(T0 + 10_000);
            assertThat(handler.fired).containsExactly("1@" + (T0 + 10_000));
        }

        private int simulate(Loop target, int millis, Runnable arrivals) {
            int passes = 0;
            for (int ms = 0; ms < millis; ms++) {
                arrivals.run();
                final long now = clock.gameMillis();
                for (int check = 0; check < CHECKS_PER_MILLISECOND && target.nextPassAt(now) <= now; check++) {
                    target.runPass(now);
                    passes++;
                }
                clock.advance(Duration.ofMillis(1));
            }
            return passes;
        }
    }

    @Nested
    class FarDeadlines {
        @Test
        void idleLoop_shouldRunNoPassBeforeTheFirstFarDeadline() {
            final SimpleMeterRegistry registry = new SimpleMeterRegistry();
            final Loop idle = TestLoops.loop("idle", clock, registry);
            for (int i = 0; i < 1_000; i++) {
                idle.timers(TimeBase.GAME).schedule(T0 + 120_000 + i * 97L, handler.spec(i));
            }

            int actual = 0;
            while (handler.fired.isEmpty()) {
                final long at = idle.nextPassAt(clock.gameMillis());
                clock.advance(Duration.ofMillis(at - clock.gameMillis()));
                idle.runPass(at);
                actual++;
            }

            assertThat(actual).isEqualTo(1);
            assertThat(handler.fired).containsExactly("0@" + (T0 + 120_000));
            assertThat(registry.get("l2nx.engine.pass")
                            .tag("loop", "idle")
                            .timer()
                            .count())
                    .isEqualTo(1);
            assertThat(idle.nextPassAt(clock.gameMillis())).isEqualTo(T0 + 120_097);
        }
    }
}
