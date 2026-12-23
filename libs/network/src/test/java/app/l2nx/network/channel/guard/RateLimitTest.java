/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.test.TestChannels;
import io.micrometer.core.instrument.Counter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class RateLimitTest {
    private EmbeddedChannel channel;

    @AfterEach
    void tearDown() {
        channel.finishAndReleaseAll();
    }

    @Nested
    class Packets {
        @Test
        void channelRead_shouldPassTheFrameAndPauseReading_whenItExceedsThePacketBurst() {
            channel = channel(packets(2, 1));

            read(3);

            assertThat(passed()).isEqualTo(3);
            assertThat(channel.config().isAutoRead()).isFalse();
            assertThat(channel.isOpen()).isTrue();
            assertThat(rateLimited("packets", "throttled")).isEqualTo(1.0);
        }

        @Test
        void channelRead_shouldResumeReading_onceTheBucketRefilled() {
            channel = channel(packets(2, 1));
            read(3);

            advance(Duration.ofMillis(999));
            assertThat(channel.config().isAutoRead()).isFalse();
            advance(Duration.ofMillis(1));

            assertThat(channel.config().isAutoRead()).isTrue();
        }

        @Test
        void channelRead_shouldPauseUntilTheWholeDebtIsPaid_whenFramesOfTheSameReadFollowTheThrottle() {
            channel = channel(packets(1, 1));

            channel.writeInbound(frame(1), frame(1), frame(1));
            advance(Duration.ofSeconds(1));
            assertThat(channel.config().isAutoRead()).isFalse();
            advance(Duration.ofSeconds(1));

            assertThat(channel.config().isAutoRead()).isTrue();
            assertThat(rateLimited("packets", "throttled")).isEqualTo(1.0);
        }
    }

    @Nested
    class Bytes {
        @Test
        void channelRead_shouldPauseReading_whenTheFrameLengthsExceedTheByteBurst() {
            channel = channel(NetworkProperties.defaults().rateLimit().toBuilder()
                    .bytes(new NetworkProperties.ByteLimit(DataSize.ofBytes(100), DataSize.ofBytes(50)))
                    .build());

            // The length header counts: 98 bytes of body take the whole burst.
            channel.writeInbound(frame(98));
            assertThat(channel.config().isAutoRead()).isTrue();
            channel.writeInbound(frame(1));

            assertThat(channel.config().isAutoRead()).isFalse();
            assertThat(rateLimited("bytes", "throttled")).isEqualTo(1.0);
            assertThat(rateLimited("packets", "throttled")).isZero();
        }
    }

    @Nested
    class Close {
        @Test
        void channelRead_shouldCloseAsFlood_whenTheConnectionWasPausedLongerThanAllowed() {
            channel = channel(packets(1, 1));
            read(21);
            advance(Duration.ofSeconds(20));
            assertThat(channel.config().isAutoRead()).isTrue();

            // 10 s are left and 10 came back meanwhile.
            read(20);
            assertThat(channel.isOpen()).as("20 s more").isTrue();
            read(1);

            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.FLOOD);
            assertThat(rateLimited("packets", "throttled")).isEqualTo(2.0);
            assertThat(rateLimited("packets", "closed")).isEqualTo(1.0);
        }

        /** One stall of the network brings such a row: what comes during a pause is over the empty bucket again. */
        @Test
        void channelRead_shouldKeepTheConnection_howeverManyShortPausesItGets() {
            channel = channel(packets(1, 1));

            for (int i = 0; i < 30; i++) {
                read(2);
                advance(Duration.ofSeconds(2));
            }

            assertThat(rateLimited("packets", "throttled")).isEqualTo(30.0);
            assertThat(channel.isOpen()).isTrue();
        }

        /** Each time the server reads on, all comes at once that the client has sent at its usual pace. */
        @Test
        void channelRead_shouldKeepAClient_whoseServerFallsBehindAgainAndAgain() {
            channel = channel(packets(80, 40));

            // For two minutes, and the next backlog begins while the client still waits for the last burst.
            for (int i = 0; i < 30; i++) {
                ReadingPauses.pause(channel, ReadingPauses.Pause.BACKLOG);
                advance(Duration.ofSeconds(3));
                ReadingPauses.resume(channel, ReadingPauses.Pause.BACKLOG);
                channel.writeInbound(frames(130));
                advance(Duration.ofSeconds(1));
            }

            assertThat(rateLimited("packets", "throttled")).isGreaterThan(3.0);
            assertThat(channel.isOpen()).isTrue();
        }

        /** Its bursts fill the queue of a server that is not behind at all. */
        @Test
        void channelRead_shouldCloseAsFlood_whenTheClientHasMadeTheBacklogItself() {
            channel = channel(packets(80, 40));

            for (int i = 0; (i < 10) && channel.isOpen(); i++) {
                channel.writeInbound(frames(460));
                ReadingPauses.pause(channel, ReadingPauses.Pause.BACKLOG);
                advance(Duration.ofMillis(50));
                ReadingPauses.resume(channel, ReadingPauses.Pause.BACKLOG);
                advance(Duration.ofSeconds(10));
            }

            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.FLOOD);
        }

        @Test
        void channelRead_shouldCloseAsFloodAgain_aMinuteAfterTheServerHasCaughtUp() {
            channel = channel(packets(1, 1));
            ReadingPauses.pause(channel, ReadingPauses.Pause.BACKLOG);
            ReadingPauses.resume(channel, ReadingPauses.Pause.BACKLOG);
            advance(Duration.ofSeconds(61));

            read(32);

            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.FLOOD);
        }

        @Test
        void channelRead_shouldCloseAsFlood_whenTheDebtExceedsAMinute() {
            channel = channel(packets(1, 1));
            // A client that catches up with the server is not closed for its pauses.
            ReadingPauses.pause(channel, ReadingPauses.Pause.BACKLOG);
            ReadingPauses.resume(channel, ReadingPauses.Pause.BACKLOG);

            channel.writeInbound(frames(60));
            assertThat(channel.isOpen()).as("59 s of debt").isTrue();
            channel.writeInbound(frames(2));

            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.FLOOD);
            assertThat(rateLimited("packets", "throttled")).isEqualTo(1.0);
            assertThat(rateLimited("packets", "closed")).isEqualTo(1.0);
        }

        @Test
        void handlerRemoved_shouldCancelTheResume_whenTheConnectionCloses() {
            channel = channel(packets(1, 1));
            read(2);

            // Through the pipeline: EmbeddedChannel.close() itself would cancel every scheduled task.
            channel.pipeline().close();

            assertThat(channel.runScheduledPendingTasks()).isEqualTo(-1);
        }
    }

    @Nested
    class Charge {
        @Test
        void charge_shouldTakeTheExtraCostFromThePacketBucket() {
            channel = channel(packets(4, 1));
            read(1);

            assertThat(RateLimit.charge(channel, 3)).isTrue();
            assertThat(channel.config().isAutoRead()).isTrue();
            assertThat(RateLimit.charge(channel, 1)).isTrue();

            assertThat(channel.config().isAutoRead()).isFalse();
            assertThat(rateLimited("packets", "throttled")).isEqualTo(1.0);
        }

        @Test
        void charge_shouldReturnFalse_whenItsThrottleClosesTheConnection() {
            channel = channel(packets(1, 1).toBuilder()
                    .pausedBeforeClose(Duration.ofSeconds(1))
                    .build());
            read(2);

            assertThat(RateLimit.charge(channel, 1)).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.FLOOD);
        }
    }

    @Nested
    class StopReading {
        @Test
        void channelRead_shouldNotResumeReading_afterTheServerStoppedReading() {
            channel = channel(packets(1, 1));
            read(2);

            RateLimit.stopReading(channel);
            advance(Duration.ofSeconds(5));

            assertThat(channel.config().isAutoRead()).isFalse();
        }
    }

    private static EmbeddedChannel channel(NetworkProperties.RateLimits limits) {
        return TestChannels.embedded(new RateLimit(limits));
    }

    private static NetworkProperties.RateLimits packets(int burst, int perSecond) {
        return NetworkProperties.defaults().rateLimit().toBuilder()
                .packets(new NetworkProperties.PacketLimit(burst, perSecond))
                .build();
    }

    private void read(int frames) {
        for (int i = 0; i < frames; i++) {
            channel.writeInbound(frame(1));
        }
    }

    private int passed() {
        int count = 0;
        for (ByteBuf frame = channel.readInbound(); frame != null; frame = channel.readInbound()) {
            frame.release();
            count++;
        }
        return count;
    }

    private void advance(Duration time) {
        channel.advanceTimeBy(time.toNanos(), TimeUnit.NANOSECONDS);
        channel.runScheduledPendingTasks();
        channel.runPendingTasks();
    }

    private double rateLimited(String bucket, String outcome) {
        final Counter counter = TestChannels.registry(channel)
                .find("l2nx.network.rate_limited")
                .tag("bucket", bucket)
                .tag("outcome", outcome)
                .counter();
        return counter == null ? 0 : counter.count();
    }

    private static Object[] frames(int count) {
        final Object[] frames = new Object[count];
        for (int i = 0; i < count; i++) {
            frames[i] = frame(1);
        }
        return frames;
    }

    private static ByteBuf frame(int body) {
        return Unpooled.buffer(body).writeZero(body);
    }
}
