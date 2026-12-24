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

    @ParameterizedTest
    @MethodSource("failures")
    void failure_shouldBeCountedForTheScript_andLeaveTheOtherTimers(Runnable broken) {
        WorldLoopExtension.runInPass(() -> {
            timers.with(npc).after(SECOND, broken);
            timers.with(npc).after(SECOND, () -> ran.add("other"));
        });

        pass(1);

        assertThat(ran).containsExactly("other");
        assertThat(meters.get("l2nx.script.failures")
                        .tag("script", "TimersTest")
                        .counter()
                        .count())
                .isEqualTo(1);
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
