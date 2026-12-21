/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.test.TestChannels;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class UnknownOpcodesTest {
    private final EmbeddedChannel channel = TestChannels.embedded();

    @AfterEach
    void tearDown() {
        channel.finishAndReleaseAll();
    }

    @Test
    void report_shouldCloseAsMalformed_whenMoreThanFiveArriveWithinAMinute() {
        report(5);
        assertThat(channel.isOpen()).isTrue();

        report(1);

        assertThat(channel.isOpen()).isFalse();
        assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.MALFORMED);
    }

    @Test
    void report_shouldKeepTheConnection_whenTheEarlierOnesAreAMinuteOld() {
        report(5);

        channel.advanceTimeBy(1, TimeUnit.MINUTES);
        report(5);

        assertThat(channel.isOpen()).isTrue();
    }

    private void report(int times) {
        for (int i = 0; i < times; i++) {
            UnknownOpcodes.report(channel);
        }
    }
}
