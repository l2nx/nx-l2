/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Lindvior;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LindviorTest {
    private static final int CAMERA = 18_669;
    private static final LocalTime VISIT = LocalTime.of(18, 58);
    private static final Duration DAY = Duration.ofDays(1);

    @ParameterizedTest(name = "after {0}: {1}")
    @CsvSource({
        "2026-12-20T12:00, 2026-12-22T18:58",
        "2026-12-22T18:57, 2026-12-22T18:58",
        "2026-12-22T18:58, 2026-12-25T18:58",
        "2026-12-24T23:59, 2026-12-25T18:58",
        "2026-12-25T18:58, 2026-12-29T18:58",
        "2026-12-26T00:00, 2026-12-29T18:58"
    })
    void visit_shouldBeOnTheNextTuesdayOrFriday(LocalDateTime moment, LocalDateTime visit) {
        assertThat(Lindvior.visitAfter(moment.atZone(ZoneOffset.UTC))).isEqualTo(visit.atZone(ZoneOffset.UTC));
    }

    @Test
    void visit_shouldBeAnnouncedOnce_whenTheTimerIsAheadOfTheClockOnTheWall() {
        final Instant visit = Instant.parse("2026-12-22T18:58:00Z");
        final Spawns spawns = mock(Spawns.class);
        try (MockedStatic<ClockBridge> bridge = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            bridge.when(ClockBridge::wallClock).thenReturn(Clock.fixed(visit.minusMillis(1), ZoneOffset.UTC));
            try (ScriptPlay play = new ScriptPlay(new Lindvior(
                    mock(Neighbours.class), mock(Scenes.class), spawns, mock(Speech.class), ScriptPlay.timers()))) {
                play.start();
                play.pass(Duration.ofMillis(1));
                verify(spawns, never()).find(CAMERA);

                bridge.when(ClockBridge::wallClock).thenReturn(Clock.fixed(visit, ZoneOffset.UTC));
                play.pass(Duration.ofMillis(1));
                verify(spawns, times(1)).find(CAMERA);

                play.pass(Duration.ofMillis(1));
                verify(spawns, times(1)).find(CAMERA);
            }
        }
    }

    @Test
    void visit_shouldBeAnnouncedAtItsTimeOnTheWall_whenTheClockOnTheWallIsSetBackDuringTheLastWait(
            ManualGameClock clock) {
        WorldLoopExtension.passAfter(untilTheNext(DayOfWeek.TUESDAY, VISIT.minusHours(2)));
        final Spawns spawns = mock(Spawns.class);
        try (ScriptPlay play = new ScriptPlay(new Lindvior(
                mock(Neighbours.class), mock(Scenes.class), spawns, mock(Speech.class), ScriptPlay.timers()))) {
            play.start();
            play.pass(Duration.ofHours(1));
            clock.advanceWall(Duration.ofHours(-1));

            play.pass(Duration.ofHours(1));
            verify(spawns, never()).find(CAMERA);

            play.pass(Duration.ofHours(1).minusMillis(1));
            verify(spawns, never()).find(CAMERA);

            play.pass(Duration.ofMillis(1));
            verify(spawns, times(1)).find(CAMERA);
        }
    }

    @ParameterizedTest(name = "loaded on {0} at 02:13: {1}, then {2}")
    @CsvSource({
        "MONDAY, TUESDAY, FRIDAY",
        "TUESDAY, TUESDAY, FRIDAY",
        "WEDNESDAY, FRIDAY, TUESDAY",
        "THURSDAY, FRIDAY, TUESDAY",
        "FRIDAY, FRIDAY, TUESDAY",
        "SATURDAY, TUESDAY, FRIDAY",
        "SUNDAY, TUESDAY, FRIDAY"
    })
    void visit_shouldBeAnnouncedAtItsTimeAndAtTheNextOne_whenTheScriptIsLoadedOnAnyDayOfTheWeek(
            DayOfWeek loaded, DayOfWeek first, DayOfWeek second) {
        WorldLoopExtension.passAfter(untilTheNext(loaded, LocalTime.of(2, 13)));
        final Spawns spawns = mock(Spawns.class);
        try (ScriptPlay play = new ScriptPlay(new Lindvior(
                mock(Neighbours.class), mock(Scenes.class), spawns, mock(Speech.class), ScriptPlay.timers()))) {
            play.start();

            passDayByDay(play, untilTheNext(first, VISIT).minusMillis(1));
            verify(spawns, never()).find(CAMERA);

            play.pass(Duration.ofMillis(1));
            verify(spawns, times(1)).find(CAMERA);

            passDayByDay(play, untilTheNext(second, VISIT).minusMillis(1));
            verify(spawns, times(1)).find(CAMERA);

            play.pass(Duration.ofMillis(1));
            verify(spawns, times(2)).find(CAMERA);
        }
    }

    private static Duration untilTheNext(DayOfWeek day, LocalTime time) {
        final ZonedDateTime now = ZonedDateTime.now(ClockBridge.wallClock());
        final ZonedDateTime thisWeek =
                now.with(TemporalAdjusters.nextOrSame(day)).with(time);
        return Duration.between(now, thisWeek.isAfter(now) ? thisWeek : thisWeek.plusWeeks(1));
    }

    // One pass over several days would let a timer run only once in them.
    private static void passDayByDay(ScriptPlay play, Duration time) {
        Duration left = time;
        while (left.compareTo(DAY) > 0) {
            play.pass(DAY);
            left = left.minus(DAY);
        }
        play.pass(left);
    }
}
