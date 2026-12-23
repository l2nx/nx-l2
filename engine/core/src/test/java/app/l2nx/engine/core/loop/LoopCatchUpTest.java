/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import static app.l2nx.engine.core.loop.TestLoops.T0;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerSpec;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import io.micrometer.core.instrument.MockClock;
import io.micrometer.core.instrument.simple.SimpleConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LoopCatchUpTest {
    private static final Duration LIMIT = Duration.ofSeconds(30);
    private static final Duration TOO_LONG =
            EngineProperties.defaults().passBudget().plusMillis(1);

    private final MockClock monotonic = new MockClock();
    private final Loop loop = new Loop(
            "world",
            TestLoops.clock(),
            TestLoops.SEED,
            EngineProperties.defaults(),
            new SimpleMeterRegistry(SimpleConfig.DEFAULT, monotonic));

    private final List<Optional<String>> outcomes = new ArrayList<>();
    private long now = T0;

    private void pass() {
        now += 100;
        loop.runPass(now);
    }

    @Test
    void whenCaughtUp_shouldTellOnce_afterAFewPassesThatFit() {
        loop.offer(l -> l.whenCaughtUp(LIMIT, outcomes::add));
        pass();
        pass();
        assertThat(outcomes).isEmpty();

        pass();
        pass();

        assertThat(outcomes).containsExactly(Optional.empty());
    }

    /** The line before the open port shows that nobody was let in earlier. */
    @Test
    void whenCaughtUp_shouldLogHowLongItTook() {
        try (RecordedLogs logs = RecordedLogs.of(CatchUp.class)) {
            loop.offer(l -> l.whenCaughtUp(LIMIT, outcomes::add));
            pass();
            loop.offer(_ -> monotonic.add(TOO_LONG));
            for (int i = 0; i <= CatchUp.STEADY_PASSES; i++) {
                pass();
            }

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    // Loops of other tests log at the same time.
                    .contains("The loop has caught up in 4 passes and 51 ms");
        }
    }

    @Test
    void whenCaughtUp_shouldBeginAnew_afterAPassThatTookTooLong() {
        loop.offer(l -> l.whenCaughtUp(LIMIT, outcomes::add));
        pass();
        pass();
        loop.offer(_ -> monotonic.add(TOO_LONG));
        pass();
        pass();
        pass();
        assertThat(outcomes).isEmpty();

        pass();

        assertThat(outcomes).containsExactly(Optional.empty());
    }

    @Test
    void whenCaughtUp_shouldWait_whileATimerFiresLate() {
        for (int i = 0; i < CatchUp.STEADY_PASSES; i++) {
            loop.timers(TimeBase.GAME)
                    .schedule(
                            T0 + 1 + (i * 100L),
                            TimerSpec.builder().handler((_, _) -> {}).build());
        }
        loop.offer(l -> l.whenCaughtUp(LIMIT, outcomes::add));

        for (int i = 0; i < CatchUp.STEADY_PASSES; i++) {
            pass();
        }
        assertThat(outcomes).isEmpty();
        for (int i = 0; i < CatchUp.STEADY_PASSES; i++) {
            pass();
        }

        assertThat(outcomes).containsExactly(Optional.empty());
    }

    @Test
    void whenCaughtUp_shouldNameWhatLags_atTheLimit() {
        loop.offer(l -> l.whenCaughtUp(LIMIT, outcomes::add));
        pass();
        loop.execute(new Slow(monotonic, LIMIT));

        pass();

        assertThat(outcomes)
                .singleElement()
                .satisfies(lag -> assertThat(lag)
                        .hasValueSatisfying(
                                text -> assertThat(text).contains("pass 2 took 30000.00 ms", Slow.class.getName())));
    }

    /** A world that loads for minutes would otherwise be at the limit before it could catch up at all. */
    @Test
    void whenCaughtUp_shouldNotCountThePassItWasAskedIn() {
        loop.offer(l -> {
            l.whenCaughtUp(LIMIT, outcomes::add);
            monotonic.add(LIMIT.multipliedBy(2));
        });
        pass();
        loop.offer(_ -> monotonic.add(TOO_LONG));
        pass();
        assertThat(outcomes).isEmpty();

        for (int i = 0; i < CatchUp.STEADY_PASSES; i++) {
            pass();
        }

        assertThat(outcomes).containsExactly(Optional.empty());
    }

    /** Else a loop with nothing to do would sleep, and the one who waits with it. */
    @Test
    void whenCaughtUp_shouldKeepTheLoopAwake() {
        loop.runPass(now);
        assertThat(loop.nextPassAt(now)).isEqualTo(Long.MAX_VALUE);

        loop.offer(l -> l.whenCaughtUp(LIMIT, outcomes::add));
        pass();

        assertThat(loop.nextPassAt(now)).isLessThan(now + 1_000);
    }

    private record Slow(MockClock clock, Duration cost) implements Runnable {
        @Override
        public void run() {
            clock.add(cost);
        }
    }
}
