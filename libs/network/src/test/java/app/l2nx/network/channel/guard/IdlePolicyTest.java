/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.TailExceptionHandler;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.test.TestChannels;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class IdlePolicyTest {
    private final EmbeddedChannel channel = TestChannels.embedded();
    private final AtomicInteger pings = new AtomicInteger();
    private final AtomicInteger farewells = new AtomicInteger();

    @Nested
    class Install {
        @Test
        void install_shouldLeaveASilentConnectionOpen_untilTheModeSwitches() {
            idle(TimeUnit.HOURS.toSeconds(1));

            assertThat(channel.isOpen()).isTrue();
        }
    }

    @Nested
    class StartPinging {
        @Test
        void startPinging_shouldPingEachIntervalAndCloseAfterThreeMisses() {
            IdlePolicy.startPinging(channel, pings::incrementAndGet);
            channel.runPendingTasks();

            idle(30);
            idle(30);
            idle(30);
            assertThat(pings.get()).isEqualTo(3);
            assertThat(channel.isOpen()).isTrue();

            idle(30);

            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.IDLE);
        }

        @Test
        void startPinging_shouldResetMisses_whenClientReads() {
            IdlePolicy.startPinging(channel, pings::incrementAndGet);
            channel.runPendingTasks();
            idle(30);
            idle(30);

            channel.writeInbound(Unpooled.buffer(1).writeByte(1));
            idle(30);
            idle(30);
            idle(30);

            assertThat(channel.isOpen()).isTrue();
            channel.finishAndReleaseAll();
        }

        @Test
        void startPinging_shouldNeitherPingNorClose_whileTheServerPausedReading() {
            IdlePolicy.startPinging(channel, pings::incrementAndGet);
            channel.runPendingTasks();
            channel.config().setAutoRead(false);

            for (int i = 0; i < 5; i++) {
                idle(30);
            }
            assertThat(pings.get()).isZero();
            assertThat(channel.isOpen()).isTrue();
            channel.config().setAutoRead(true);
            idle(30);

            assertThat(pings.get()).isEqualTo(1);
        }

        /** Its network is gone without a word, and the server falls behind again and again. */
        @Test
        void startPinging_shouldCloseAClientThatHasGone_thoughTheReadingIsPausedInBetween() {
            IdlePolicy.startPinging(channel, pings::incrementAndGet);
            channel.runPendingTasks();
            channel.writeInbound(Unpooled.buffer(1).writeByte(1));

            int read = 0;
            while (channel.isOpen() && (read < 10)) {
                ReadingPauses.pause(channel, ReadingPauses.Pause.BACKLOG);
                idle(30);
                ReadingPauses.resume(channel, ReadingPauses.Pause.BACKLOG);
                idle(30);
                read++;
            }

            assertThat(read).as("the third miss and one more").isEqualTo(4);
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.IDLE);
        }

        @Test
        void startPinging_shouldDoNothing_whenTheChannelHasClosed() {
            channel.close();

            assertThatCode(() -> IdlePolicy.startPinging(channel, pings::incrementAndGet))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    class ExtendReadTimeout {
        @Test
        void extendReadTimeout_shouldRunTheFarewellOnceAndCountIdle_afterTheNewBound() {
            IdlePolicy.extendReadTimeout(channel, Duration.ofMinutes(5), this::farewell);
            channel.runPendingTasks();

            idle(299);
            assertThat(farewells.get()).isZero();

            idle(1);

            assertThat(farewells.get()).isEqualTo(1);
            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.IDLE);
            assertThat(closed(CloseReason.IDLE)).isEqualTo(1.0);
            assertThat(closed(CloseReason.TIMEOUT)).isZero();
        }

        @Test
        void extendReadTimeout_shouldLeaveTheConnectionToTheFarewell_untilTheNextReadIdle() {
            IdlePolicy.extendReadTimeout(channel, Duration.ofMinutes(5), farewells::incrementAndGet);
            channel.runPendingTasks();

            idle(300);
            assertThat(farewells.get()).isEqualTo(1);
            assertThat(channel.isOpen()).isTrue();

            idle(300);

            assertThat(farewells.get()).isEqualTo(1);
            assertThat(channel.isOpen()).isFalse();
            assertThat(closed(CloseReason.IDLE)).isEqualTo(1.0);
        }

        private void farewell() {
            farewells.incrementAndGet();
            Connections.close(channel, CloseReason.TIMEOUT);
        }

        private double closed(CloseReason reason) {
            return TestChannels.registry(channel)
                    .get("l2nx.network.closed")
                    .tag("reason", reason.tag())
                    .counter()
                    .count();
        }

        @Test
        void extendReadTimeout_shouldDoNothing_whenTheChannelHasClosed() {
            channel.close();

            assertThatCode(() ->
                            IdlePolicy.extendReadTimeout(channel, Duration.ofMinutes(5), farewells::incrementAndGet))
                    .doesNotThrowAnyException();
        }
    }

    IdlePolicyTest() {
        IdlePolicy.install(channel.pipeline(), NetworkProperties.defaults());
        channel.pipeline().addLast(TailExceptionHandler.INSTANCE);
    }

    private void idle(long seconds) {
        channel.advanceTimeBy(seconds, TimeUnit.SECONDS);
        channel.runScheduledPendingTasks();
    }
}
