/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SavedDatesTest {
    private static final ServerValue COMES_AT = ServerValue.named("Sailren", "comesAt");
    private static final Duration DAY = Duration.ofDays(1);

    private final List<String> ran = new ArrayList<>();

    @BeforeEach
    void storeNothing() {
        new ServerValues(null, null);
    }

    @Test
    void runAt_shouldRunOnce_whenTheDateComes_alsoAfterMoreThanADay() {
        final SavedDates dates = dates();
        final Instant date = WorldLoopExtension.WALL_START.plus(DAY.multipliedBy(3));
        WorldLoopExtension.runInPass(() -> dates.runAt(COMES_AT, date, () -> ran.add("back")));
        WorldLoopExtension.passAfter(DAY.multipliedBy(2));
        assertThat(ran).isEmpty();

        WorldLoopExtension.passAfter(DAY);
        WorldLoopExtension.passAfter(DAY);

        assertThat(ran).containsExactly("back");
    }

    @Test
    void runAt_shouldForgetTheEarlierCode_whenTheDateIsMoved() {
        final SavedDates dates = dates();
        WorldLoopExtension.runInPass(() -> {
            dates.runAt(COMES_AT, now().plus(DAY), () -> ran.add("first"));
            dates.runAt(COMES_AT, now().plus(DAY.multipliedBy(2)), () -> ran.add("second"));
        });

        WorldLoopExtension.passAfter(DAY);
        assertThat(ran).isEmpty();
        WorldLoopExtension.passAfter(DAY);

        assertThat(ran).containsExactly("second");
    }

    @Test
    void resume_shouldRunTheCodeOfTheNewServer_whenTheDateCameWhileItWasDown() {
        WorldLoopExtension.runInPass(() -> COMES_AT.set(now().minus(DAY).toEpochMilli()));
        final SavedDates after = dates();

        final boolean resumed = WorldLoopExtension.callInPass(() -> after.resume(COMES_AT, () -> ran.add("back")));
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        assertThat(resumed).isTrue();
        assertThat(ran).containsExactly("back");
        final SavedDates afterTheNextRestart = dates();
        assertThat(WorldLoopExtension.callInPass(() -> afterTheNextRestart.resume(COMES_AT, () -> ran.add("again"))))
                .isFalse();
    }

    @Test
    void resume_shouldSayThatThereIsNoDate() {
        final SavedDates dates = dates();

        assertThat(WorldLoopExtension.callInPass(() -> dates.resume(COMES_AT, () -> ran.add("back"))))
                .isFalse();
    }

    private static Instant now() {
        return Instant.ofEpochMilli(ClockBridge.wallMillis());
    }

    private SavedDates dates() {
        return new SavedDates(new ScriptGuard(new SimpleMeterRegistry()));
    }
}
