/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.pvp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PvpFlagWatchTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    /** Each that ends leaves the set in the middle of the walk. */
    @Test
    void run_shouldEndEveryFlagWhoseTimeIsOver() {
        final Player first = flagged(-1_000);
        final Player second = flagged(-1_000);

        WorldLoopExtension.runInPass(() -> PvpFlagWatch.getInstance().run());

        assertThat(flagOf(first)).isZero();
        assertThat(flagOf(second)).isZero();
    }

    /** The client lets the name blink for the last twenty seconds. */
    @ParameterizedTest(name = "{0} ms left: {1}")
    @CsvSource({"60000, 1", "10000, 2"})
    void run_shouldLetAFlagBlinkBeforeItEnds(int left, int expected) {
        final Player player = flagged(left);

        WorldLoopExtension.runInPass(() -> PvpFlagWatch.getInstance().run());

        assertThat(flagOf(player)).isEqualTo(expected);
    }

    private static Player flagged(int millis) {
        final Player player = mock(Player.class);
        WorldLoopExtension.runInPass(() -> PvpFlag.raiseFor(player, Duration.ofMillis(millis)));
        return player;
    }

    private static int flagOf(Player player) {
        return WorldLoopExtension.callInPass(() -> (int) PvpFlag.of(player));
    }
}
