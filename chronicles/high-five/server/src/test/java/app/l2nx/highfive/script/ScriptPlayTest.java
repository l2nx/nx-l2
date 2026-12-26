/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptPlayTest {
    private static final ServerValue DATE = ServerValue.named("ScriptPlayTest", "date");
    private static final Duration HOUR = Duration.ofHours(1);

    @Nested
    class Pass {
        @BeforeEach
        void storeNothing() {
            ServerValuesFixture.startEmpty();
        }

        @Test
        void pass_shouldFail_whenATimerOfTheScriptThrows() {
            final IllegalStateException failure = new IllegalStateException("timer");
            final Timers timers = ScriptPlay.timers();
            final Script script =
                    on -> on.whenLoaded(() -> timers.with(Lives.begin()).after(HOUR, () -> {
                        throw failure;
                    }));

            assertPassThrows(script, failure);
        }

        @Test
        void pass_shouldFail_whenASavedDateOfTheScriptThrows() {
            final IllegalStateException failure = new IllegalStateException("saved date");
            final SavedDates dates = ScriptPlay.dates();
            final Script script = on -> on.whenLoaded(() -> dates.runAt(
                    DATE, Instant.ofEpochMilli(ClockBridge.wallMillis()).plus(HOUR), () -> {
                        throw failure;
                    }));

            assertPassThrows(script, failure);
        }

        /** The tests of a class share one loop, so the second run meets the timer of the first. */
        @RepeatedTest(2)
        void pass_shouldGoOn_whenATimerOfAnEarlierTestIsDue() {
            assertThatCode(() -> WorldLoopExtension.passAfter(HOUR)).doesNotThrowAnyException();

            final Timers timers = ScriptPlay.timers();
            WorldLoopExtension.runInPass(() -> timers.with(Lives.begin()).after(HOUR, () -> {
                throw new IllegalStateException("left behind");
            }));
        }

        private static void assertPassThrows(Script script, Throwable failure) {
            try (ScriptPlay play = new ScriptPlay(script)) {
                play.start();

                assertThatThrownBy(() -> play.pass(HOUR)).isSameAs(failure);
            }
        }
    }
}
