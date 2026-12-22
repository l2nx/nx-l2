/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayTimesTest {
    private final Player player = mock(Player.class);

    @Test
    void seconds_shouldAddTheSessionToTheEarlierOnes() {
        WorldLoopExtension.runInPass(() -> PlayTimes.startWith(player, 100, null));

        WorldLoopExtension.passAfter(Duration.ofSeconds(40));

        assertThat(secondsNow()).isEqualTo(140);
        assertThat(WorldLoopExtension.<Long>callInPass(() -> PlayTimes.sessionOf(player)))
                .isEqualTo(40_000);
    }

    @Test
    void seconds_shouldKeepWhatWasPlayed_whenTheCharacterStaysToTrade() {
        WorldLoopExtension.runInPass(() -> PlayTimes.startWith(player, 100, null));
        WorldLoopExtension.passAfter(Duration.ofSeconds(40));
        WorldLoopExtension.runInPass(() -> PlayTimes.stop(player));

        WorldLoopExtension.passAfter(Duration.ofSeconds(1_000));

        assertThat(secondsNow()).isEqualTo(140);
    }

    @Test
    void sessionOf_shouldBeZero_forACharacterThatWasNeverLoaded() {
        assertThat(WorldLoopExtension.<Long>callInPass(() -> PlayTimes.sessionOf(player)))
                .isZero();
    }

    /** The time in the game would count as time away at the next login. */
    @Test
    void leaving_shouldTakeTheTimeOfTheLogout_forTheLastAccess() {
        final Instant before = ClockBridgeExtension.WALL_START.minus(Duration.ofDays(1));
        final Instant login = WorldLoopExtension.callInPass(() -> {
            PlayTimes.startWith(player, 100, before);
            return PlayTimes.lastAccessOf(player);
        });
        WorldLoopExtension.passAfter(Duration.ofSeconds(40));

        WorldLoopExtension.runInPass(() -> new PlayTimes().leaving(player));

        assertThat(WorldLoopExtension.<Instant>callInPass(() -> PlayTimes.lastAccessOf(player)))
                .isEqualTo(login.plusSeconds(40));
        assertThat(WorldLoopExtension.<Long>callInPass(() -> PlayTimes.previousAccessOf(player)))
                .isEqualTo(before.toEpochMilli());
    }

    private long secondsNow() {
        return WorldLoopExtension.callInPass(() -> PlayTimes.secondsOf(player, ClockBridge.gameMillis()));
    }
}
