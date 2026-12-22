/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PacketLimitTest {
    private final FloodProtectors limits = new FloodProtectors(mock(GameClient.class));

    @Test
    void admits_shouldLetABurstThroughAndRefillByGameTime_andWhatIsShownTogether() {
        assertThat(admitted(PacketLimit.ROTATION)).isEqualTo(20);
        assertThat(admitted(PacketLimit.GESTURE)).as("all the viewers get").isEqualTo(10);
        assertThat(admitted(PacketLimit.CLAN_ACTION)).as("not for the viewers").isEqualTo(2);

        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        assertThat(admitted(PacketLimit.ROTATION)).as("a second later").isEqualTo(10);
    }

    @Test
    void admits_shouldLetALeaderInviteAWholeParty_thenOneInThreeSeconds() {
        assertThat(admitted(PacketLimit.QUESTION)).isEqualTo(8);

        WorldLoopExtension.passAfter(Duration.ofSeconds(3));
        assertThat(admitted(PacketLimit.QUESTION)).isEqualTo(1);
    }

    private int admitted(PacketLimit kind) {
        return WorldLoopExtension.callInPass(() ->
                (int) IntStream.range(0, 40).filter(_ -> limits.admits(kind)).count());
    }
}
