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
        WorldLoopExtension.runInPass(() -> PlayTimes.startWith(player, 100));

        WorldLoopExtension.passAfter(Duration.ofSeconds(40));

        assertThat(secondsNow()).isEqualTo(140);
        assertThat(WorldLoopExtension.<Long>callInPass(() -> PlayTimes.sessionOf(player)))
                .isEqualTo(40_000);
    }

    @Test
    void seconds_shouldKeepWhatWasPlayed_whenTheCharacterStaysToTrade() {
        WorldLoopExtension.runInPass(() -> PlayTimes.startWith(player, 100));
        WorldLoopExtension.passAfter(Duration.ofSeconds(40));
        WorldLoopExtension.runInPass(() -> PlayTimes.stop(player));

        WorldLoopExtension.passAfter(Duration.ofSeconds(1_000));

        assertThat(secondsNow()).isEqualTo(140);
    }

    @Test
    void seconds_shouldBeZero_forACharacterThatWasNeverLoaded() {
        assertThat(secondsNow()).isZero();
        assertThat(WorldLoopExtension.<Long>callInPass(() -> PlayTimes.sessionOf(player)))
                .isZero();
    }

    private long secondsNow() {
        return WorldLoopExtension.callInPass(() -> PlayTimes.secondsOf(player, ClockBridge.gameMillis()));
    }
}
