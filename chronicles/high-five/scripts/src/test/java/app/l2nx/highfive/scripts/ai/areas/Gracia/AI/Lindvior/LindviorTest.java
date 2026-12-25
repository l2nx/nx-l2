/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Lindvior;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LindviorTest {
    private static final int CAMERA = 18_669;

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
        final Clock behind = Clock.fixed(Instant.parse("2026-12-22T18:57:59.999Z"), ZoneOffset.UTC);
        final Spawns spawns = mock(Spawns.class);
        try (MockedStatic<ClockBridge> bridge = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            bridge.when(ClockBridge::wallClock).thenReturn(behind);
            try (ScriptPlay play = new ScriptPlay(new Lindvior(
                    mock(Neighbours.class), mock(Scenes.class), spawns, mock(Speech.class), ScriptPlay.timers()))) {
                play.start();
                play.pass(Duration.ofMillis(1));
                verify(spawns, times(1)).find(CAMERA);

                play.pass(Duration.ofMillis(1));
                verify(spawns, times(1)).find(CAMERA);
            }
        }
    }
}
