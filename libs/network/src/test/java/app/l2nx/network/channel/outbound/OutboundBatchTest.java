/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.netty.buffer.Unpooled;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OutboundBatchTest {
    private final OutboundBatch batch = new OutboundBatch(1, new AtomicLong());

    @BeforeEach
    void fill() {
        batch.add(
                new OutboundBatch.Receiver[] {mock(OutboundBatch.Receiver.class)},
                1,
                Unpooled.buffer().writeInt(1),
                false);
    }

    @Test
    void reading_shouldBeOver_onceTheEventLoopHasRunTheBatch() {
        assertThat(batch.reading().getAsBoolean()).isFalse();

        batch.run();

        assertThat(batch.reading().getAsBoolean()).isTrue();
    }

    /** One before it, with the same array, still waits in the queue of the event loop that is behind. */
    @Test
    void reading_shouldGoOn_whenTheBatchWasTooMuch() {
        batch.overrun();

        assertThat(batch.reading().getAsBoolean()).isFalse();
    }
}
