/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TimersTest {
    private static final Duration SECOND = Duration.ofSeconds(1);

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final Timers timers = new Timers(new ScriptGuard(meters));
    private final Npc npc = mock(Npc.class);
    private final List<String> ran = new ArrayList<>();

    @Test
    void after_shouldRunOnce_whenTheDelayIsOver() {
        WorldLoopExtension.runInPass(() -> timers.with(npc).after(SECOND, () -> ran.add("once")));

        pass(1);
        pass(3);

        assertThat(ran).containsExactly("once");
    }

    @Test
    void every_shouldRunWithEachPeriod_untilTheScopeIsCancelled() {
        final TimerScope scope = WorldLoopExtension.callInPass(() -> timers.with(npc));
        WorldLoopExtension.runInPass(() -> scope.every(SECOND, () -> ran.add("tick")));

        pass(1);
        pass(1);
        WorldLoopExtension.runInPass(scope::cancelAll);
        pass(5);

        assertThat(ran).containsExactly("tick", "tick");
    }

    @Test
    void every_shouldWaitTheFirstDelay_thenThePeriod() {
        WorldLoopExtension.runInPass(
                () -> timers.with(npc).every(SECOND, Duration.ofSeconds(10), () -> ran.add("tick")));

        pass(1);
        pass(9);
        assertThat(ran).containsExactly("tick");
        pass(1);

        assertThat(ran).containsExactly("tick", "tick");
    }

    @Test
    void every_shouldStop_whenItsOwnCodeCancelsTheScope() {
        final TimerScope scope = WorldLoopExtension.callInPass(() -> timers.with(npc));
        WorldLoopExtension.runInPass(() -> scope.every(SECOND, () -> {
            ran.add("tick");
            scope.cancelAll();
        }));

        pass(1);
        pass(5);

        assertThat(ran).containsExactly("tick");
    }

    @Test
    void timers_shouldEnd_whenTheLifeOfTheirOwnerEnds() {
        WorldLoopExtension.runInPass(() -> {
            timers.with(npc).after(SECOND, () -> ran.add("of the first life"));
            Lives.end(npc);
            timers.with(npc).after(SECOND, () -> ran.add("of the next life"));
        });

        pass(1);

        assertThat(ran).containsExactly("of the next life");
    }

    @Test
    void isRunning_shouldEnd_withTheTimerAndWithTheLifeOfItsOwner() {
        final TimerScope done = WorldLoopExtension.callInPass(() -> timers.with(npc));
        final TimerScope ended = WorldLoopExtension.callInPass(() -> timers.with(npc));
        WorldLoopExtension.runInPass(() -> {
            done.after(SECOND, () -> {});
            assertThat(done.isRunning()).isTrue();
        });
        pass(1);
        WorldLoopExtension.runInPass(() -> {
            ended.after(SECOND, () -> {});
            Lives.end(npc);

            assertThat(done.isRunning()).isFalse();
            assertThat(ended.isRunning()).isFalse();
        });
    }

    @Test
    void after_shouldNotStart_forAnNpcThatDecayed() {
        when(npc.isDecayed()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> timers.with(npc).after(SECOND, () -> ran.add("late")));
        pass(1);

        assertThat(ran).isEmpty();
    }

    @Test
    void after_shouldNotStart_forAPlayerWhoIsNotInTheWorld() {
        final Player player = mock(Player.class);
        final PlayerLives lives = new PlayerLives();

        WorldLoopExtension.runInPass(() -> {
            lives.entered(player);
            timers.with(player).after(SECOND, () -> ran.add("before leaving"));
            lives.leaving(player);
            timers.with(player).after(SECOND, () -> ran.add("after leaving"));
        });
        pass(1);

        assertThat(ran).isEmpty();
    }

    @Test
    void after_shouldRefuseMoreThanADay() {
        assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                        () -> timers.with(npc).after(Duration.ofHours(25), () -> ran.add("late"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void inTurn_shouldRunThePiecesInTheirOrder_afterAnotherCrowd() {
        final TimerScope scope = WorldLoopExtension.callInPass(() -> timers.with(npc));
        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                scope.inTurn(() -> ran.add("first"));
                timers.with(npc).inTurn(() -> ran.add("second"));

                assertThat(ran).isEmpty();
                assertThat(scope.isRunning()).isTrue();
            });

            others.end();
        }

        assertThat(ran).containsExactly("first", "second");
        assertThat(WorldLoopExtension.callInPass(scope::isRunning)).isFalse();
    }

    @ParameterizedTest(name = "the life of the owner ends: {0}")
    @ValueSource(booleans = {true, false})
    void inTurn_shouldNotRun_whatStillWaitsAtTheEnd(boolean endsTheLife) {
        final TimerScope scope = WorldLoopExtension.callInPass(() -> timers.with(npc));
        try (BusyMassWork others = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> {
                scope.inTurn(() -> ran.add("late"));
                if (endsTheLife) {
                    Lives.end(npc);
                    scope.inTurn(() -> ran.add("after the end"));
                } else {
                    scope.cancelAll();
                }
            });

            others.end();
        }

        assertThat(ran).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("failures")
    void failureOfAPiece_shouldBeCountedForTheScript_andLeaveTheOtherPieces(Runnable broken) {
        WorldLoopExtension.runInPass(() -> {
            final TimerScope scope = timers.with(npc);
            scope.inTurn(broken);
            scope.inTurn(() -> ran.add("other"));
        });

        assertThat(ran).containsExactly("other");
        assertThat(failuresOf("TimersTest")).isEqualTo(1);
    }

    @Test
    void failureOfAPiece_shouldNameTheScriptItWorksFor() {
        WorldLoopExtension.runInPass(() -> timers.with(npc).inTurn(OfAScript.CODE, () -> {
            throw new IllegalStateException("broken piece");
        }));

        assertThat(failuresOf("OfAScript")).isEqualTo(1);
    }

    @ParameterizedTest
    @MethodSource("failures")
    void failure_shouldBeCountedForTheScript_andLeaveTheOtherTimers(Runnable broken) {
        WorldLoopExtension.runInPass(() -> {
            timers.with(npc).after(SECOND, broken);
            timers.with(npc).after(SECOND, () -> ran.add("other"));
        });

        pass(1);

        assertThat(ran).containsExactly("other");
        assertThat(failuresOf("TimersTest")).isEqualTo(1);
    }

    private double failuresOf(String script) {
        return meters.get("l2nx.script.failures")
                .tag("script", script)
                .counter()
                .count();
    }

    private static List<Runnable> failures() {
        return List.of(
                () -> {
                    throw new IllegalStateException("broken timer");
                },
                () -> {
                    throw new StackOverflowError();
                },
                () -> {
                    throw new NoClassDefFoundError();
                });
    }

    private static void pass(int seconds) {
        WorldLoopExtension.passAfter(Duration.ofSeconds(seconds));
    }
}

/** A class of its own, as each script is one. */
final class OfAScript {
    static final Runnable CODE = () -> {};

    private OfAScript() {}
}
