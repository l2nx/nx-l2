/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.TailExceptionHandler;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.RecordingExecutor;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.buffer.UnpooledHeapByteBuf;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

class OutboundQueueTest {
    private final FlushCounter flushes = new FlushCounter();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final NetworkMetrics metrics = new NetworkMetrics(registry);

    @Nested
    class Send {
        @Test
        void send_shouldWriteInOrderAndFlushOncePerDrain() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final OutboundQueue queue = OutboundQueue.of(channel);

            queue.send(frame(1));
            queue.send(frame(2));
            queue.send(frame(3));
            channel.runPendingTasks();

            assertThat(readPayloads(channel, 3)).containsExactly(1, 2, 3);
            assertThat(flushes.count).isEqualTo(1);
            channel.finishAndReleaseAll();
        }

        @Test
        void send_shouldCloseWithOutboundLimit_whenPendingBytesExceedLimit() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults().toBuilder()
                    .outboundLimit(DataSize.ofBytes(8))
                    .build());
            final ByteBuf big =
                    Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 16).writeZero(16);

            OutboundQueue.of(channel).send(big);
            channel.runPendingTasks();

            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.OUTBOUND_LIMIT);
            assertThat(big.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void send_shouldCountBytesWaitingInTheChannel_whenCheckingTheLimit() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults().toBuilder()
                    .outboundLimit(DataSize.ofBytes(24))
                    .build());
            channel.write(Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 16).writeZero(16));

            OutboundQueue.of(channel).send(frame(1));

            assertThat(channel.isOpen()).as("closed by send, before any drain").isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.OUTBOUND_LIMIT);
            channel.finishAndReleaseAll();
        }

        @Test
        void send_shouldReleaseAndCountDrop_whenClosing() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            channel.close();
            final ByteBuf frame = frame(1);

            OutboundQueue.of(channel).send(frame);
            channel.runPendingTasks();

            assertThat(frame.refCnt()).isZero();
            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "closed")
                            .counter()
                            .count())
                    .isEqualTo(1.0);
            channel.finishAndReleaseAll();
        }

        @Test
        void send_shouldCountTheDropOnItsOwnMetrics_whenTheChannelHasNoMetricsAttribute() {
            final EmbeddedChannel channel =
                    new EmbeddedChannel(new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), metrics));
            channel.close();
            final ByteBuf frame = frame(1);

            OutboundQueue.of(channel).send(frame);

            assertThat(frame.refCnt()).isZero();
            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "closed")
                            .counter()
                            .count())
                    .isEqualTo(1.0);
            channel.finishAndReleaseAll();
        }
    }

    @Nested
    class Drain {
        @Test
        void drain_shouldTakeAtMostOneBatchPerRun() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final OutboundQueue queue = OutboundQueue.of(channel);
            for (int i = 0; i < OutboundQueue.DRAIN_BATCH + 10; i++) {
                queue.send(frame(i));
            }

            channel.runPendingTasks();

            assertThat(channel.outboundMessages()).as("one buffer per run").hasSize(2);
            assertThat(readPayloads(channel, OutboundQueue.DRAIN_BATCH + 10)).isSorted();
            channel.finishAndReleaseAll();
        }

        @Test
        void drain_shouldReleaseAndCountDrop_whenTheChannelClosedWithFramesQueued() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final ByteBuf first = frame(1);
            final ByteBuf second = frame(2);
            OutboundQueue.of(channel).send(first);
            OutboundQueue.of(channel).send(second);

            // pipeline().close() skips the pending tasks that EmbeddedChannel.close() runs first, like an IO-thread
            // close.
            channel.pipeline().close();
            channel.runPendingTasks();

            assertThat(first.refCnt()).isZero();
            assertThat(second.refCnt()).isZero();
            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "closed")
                            .counter()
                            .count())
                    .isEqualTo(2.0);
            channel.finishAndReleaseAll();
        }

        @Test
        void drain_shouldReleaseFrames_whenTheEventLoopTerminatesWithTheDrainDropped() {
            final RecordingExecutor executor = new RecordingExecutor();
            final EmbeddedChannel channel = TestChannels.embedded();
            channel.pipeline()
                    .addLast(executor, new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), metrics));
            final ByteBuf first = frame(1);
            final ByteBuf second = frame(2);
            executor.shutDown();

            OutboundQueue.of(channel).send(first);
            OutboundQueue.of(channel).send(second);
            assertThat(executor.pending())
                    .as("the drain was accepted, never run")
                    .isEqualTo(1);
            assertThat(first.refCnt()).isEqualTo(1);
            executor.terminate();

            assertThat(first.refCnt()).isZero();
            assertThat(second.refCnt()).isZero();
            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "closed")
                            .counter()
                            .count())
                    .isEqualTo(2.0);
            channel.finishAndReleaseAll();
        }

        @Test
        void drain_shouldWatchTheTerminationOnce_whenSeveralDrainsAreAcceptedDuringShutdown() {
            final RecordingExecutor executor = new RecordingExecutor();
            final EmbeddedChannel channel = TestChannels.embedded();
            channel.pipeline()
                    .addLast(executor, new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), metrics));
            final OutboundQueue queue = OutboundQueue.of(channel);
            final ByteBuf second = frame(2);
            executor.shutDown();

            queue.send(frame(1));
            executor.runNext();
            queue.send(second);
            executor.terminate();

            assertThat(executor.terminationListeners()).isEqualTo(1);
            assertThat(second.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }
    }

    @Nested
    class Append {
        @Test
        void append_shouldCloseTheConnectionAndReleaseTheQueue_whenMemoryRunsOut() {
            final EmbeddedChannel channel = TestChannels.embedded(
                    new OutboundQueue(new FailingCipher(), NetworkProperties.defaults(), metrics),
                    TailExceptionHandler.INSTANCE);
            final OutboundQueue queue = OutboundQueue.of(channel);
            final ByteBuf first = frame(1);
            final ByteBuf second = frame(2);

            queue.send(first);
            queue.send(second);
            channel.runPendingTasks();

            assertThat(channel.isOpen()).isFalse();
            assertThat(first.refCnt()).isZero();
            assertThat(second.refCnt()).isZero();
            assertThat(queue.pendingBytes()).isZero();
            channel.finishAndReleaseAll();
        }
    }

    @Nested
    class SendAndClose {
        @Test
        void sendAndClose_shouldWriteFrameThenCloseAndReleaseLaterFrames() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final OutboundQueue queue = OutboundQueue.of(channel);
            final ByteBuf late = frame(9);

            final ChannelFuture closed = queue.sendAndClose(frame(7));
            queue.send(late);
            channel.runPendingTasks();

            assertThat(closed.isDone()).isTrue();
            assertThat(channel.isOpen()).isFalse();
            assertThat(readPayloads(channel, 1)).containsExactly(7);
            assertThat(late.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void sendAndClose_shouldSendEverythingAtOnce_whenTheFlushRateIsSpent() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final OutboundQueue queue = OutboundQueue.of(channel);
            spendFlushRate(channel);
            queue.send(frame(1));
            channel.runPendingTasks();
            assertThat(channel.outboundMessages())
                    .as("waits for its flush slot")
                    .isEmpty();

            queue.sendAndClose(frame(2));
            channel.runPendingTasks();

            assertThat(channel.isOpen()).isFalse();
            assertThat(readPayloads(channel, 2)).containsExactly(1, 2);
            channel.finishAndReleaseAll();
        }

        @Test
        void sendAndClose_shouldCloseOnlyOnceEverythingIsWritten_whenTheLastFrameFillsTheBuffer() {
            final HeldWrites writes = new HeldWrites();
            final EmbeddedChannel channel = TestChannels.embedded(
                    writes, new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), metrics));
            final int payload = OutboundBuffer.FULL;

            OutboundQueue.of(channel)
                    .sendAndClose(Frames.allocate(UnpooledByteBufAllocator.DEFAULT, payload)
                            .writeZero(payload));
            channel.runPendingTasks();

            assertThat(channel.isOpen()).as("the socket has taken nothing yet").isTrue();
            writes.complete();
            channel.runPendingTasks();
            assertThat(channel.isOpen()).isFalse();
            channel.finishAndReleaseAll();
        }

        @Test
        void sendAndClose_shouldCloseAsSlow_whenTheClientNeverTakesTheLastFrame() {
            final Duration timeout = NetworkProperties.defaults().slowClientTimeout();
            final EmbeddedChannel channel = TestChannels.embedded(
                    new HeldWrites(), new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), metrics));

            OutboundQueue.of(channel).sendAndClose(frame(1));
            channel.runPendingTasks();
            channel.advanceTimeBy(timeout.toMillis() - 1, TimeUnit.MILLISECONDS);
            channel.runScheduledPendingTasks();
            assertThat(channel.isOpen()).as("it may still take it").isTrue();
            channel.advanceTimeBy(1, TimeUnit.MILLISECONDS);
            channel.runScheduledPendingTasks();

            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.SLOW);
            channel.finishAndReleaseAll();
        }

        @Test
        void sendAndClose_shouldSendTheLastFrame_whenItReusesTheObjectOfTheFrameJustSent() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final OutboundQueue queue = OutboundQueue.of(channel);
            // As a pooled buffer another thread gets the moment the drain releases it.
            final ByteBuf recycled = new UnpooledHeapByteBuf(UnpooledByteBufAllocator.DEFAULT, 6, 6) {
                private boolean reused;

                @Override
                public boolean release() {
                    if (reused) {
                        return super.release();
                    }
                    reused = true;
                    setIntLE(Frames.HEADER, 2);
                    queue.sendAndClose(this);
                    return false;
                }
            };
            recycled.writeZero(Frames.HEADER).writeIntLE(1);

            queue.send(recycled);
            channel.runPendingTasks();

            assertThat(readPayloads(channel, 2)).containsExactly(1, 2);
            assertThat(channel.isOpen()).isFalse();
            channel.finishAndReleaseAll();
        }

        @Test
        void sendAndClose_shouldClose_whenTheLastFrameCannotBeSealed() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final ByteBuf frame = UnpooledByteBufAllocator.DEFAULT.buffer(1).writeByte(1);

            OutboundQueue.of(channel).sendAndClose(frame);
            channel.runPendingTasks();

            assertThat(channel.isOpen()).isFalse();
            assertThat(frame.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }
    }

    @Nested
    class ChannelWritabilityChanged {
        @Test
        void writability_shouldCloseSlowClient_afterSlowClientTimeout() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());

            channel.unsafe().outboundBuffer().setUserDefinedWritability(1, false);
            // User-defined writability changes fire through a task on the event loop.
            channel.runPendingTasks();
            channel.advanceTimeBy(9, TimeUnit.SECONDS);
            channel.runScheduledPendingTasks();
            assertThat(channel.isOpen()).isTrue();
            channel.advanceTimeBy(1, TimeUnit.SECONDS);
            channel.runScheduledPendingTasks();

            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.SLOW);
            assertThat(registry.get("l2nx.network.unwritable").counter().count())
                    .isEqualTo(1.0);
            channel.finishAndReleaseAll();
        }

        @Test
        void writability_shouldCancelSlowClientTimer_whenWritableAgain() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());

            channel.unsafe().outboundBuffer().setUserDefinedWritability(1, false);
            channel.runPendingTasks();
            channel.unsafe().outboundBuffer().setUserDefinedWritability(1, true);
            channel.runPendingTasks();
            channel.advanceTimeBy(30, TimeUnit.SECONDS);
            channel.runScheduledPendingTasks();

            assertThat(channel.isOpen()).isTrue();
            channel.finishAndReleaseAll();
        }
    }

    @Nested
    class Close {
        @Test
        void close_shouldSendTheOpenBuffer_whenTheChannelClosesInOrder() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            spendFlushRate(channel);
            OutboundQueue.of(channel).send(frame(1));
            channel.runPendingTasks();

            channel.pipeline().close();

            assertThat(readPayloads(channel, 1)).containsExactly(1);
            assertThat(OutboundQueue.of(channel).pendingBytes()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void close_shouldDropTheOpenBuffer_whenTheConnectionIsAborted() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            spendFlushRate(channel);
            OutboundQueue.of(channel).send(frame(1));
            channel.runPendingTasks();
            assertThat(OutboundQueue.of(channel).pendingBytes()).isEqualTo(6);

            OutboundQueue.of(channel).close(CloseReason.ERROR);

            assertThat(channel.outboundMessages()).isEmpty();
            assertThat(OutboundQueue.of(channel).pendingBytes()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void close_shouldReleaseQueuedFrames() {
            final EmbeddedChannel channel = channel(NetworkProperties.defaults());
            final ByteBuf first = frame(1);
            final ByteBuf second = frame(2);
            OutboundQueue.of(channel).send(first);
            OutboundQueue.of(channel).send(second);

            OutboundQueue.of(channel).close(CloseReason.ERROR);
            channel.runPendingTasks();

            assertThat(first.refCnt()).isZero();
            assertThat(second.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }
    }

    @Nested
    class Handoff {
        private final RecordingExecutor executor = new RecordingExecutor();
        private final OutboundHandoff handoff = new OutboundHandoff();

        @Test
        void send_shouldGoWithTheBatchOfTheHandoff_whenItIsOpen() {
            final EmbeddedChannel first = onExecutor();
            final EmbeddedChannel second = onExecutor();
            handoff.open();
            OutboundQueue.of(first).send(frame(1), handoff);
            OutboundQueue.of(second).send(frame(2), handoff);
            OutboundQueue.of(first).send(frame(3), handoff);
            assertThat(executor.pending()).isZero();

            handoff.wake();

            assertThat(executor.immediate()).as("one task for both").isEqualTo(1);
            executor.runAll();
            assertThat(readPayloads(first, 2)).containsExactly(1, 3);
            assertThat(readPayloads(second, 1)).containsExactly(2);
            assertThat(flushes.count).as("one flush per connection").isEqualTo(2);
            first.finishAndReleaseAll();
            second.finishAndReleaseAll();
        }

        @Test
        void send_shouldGoBeforeTheBatch_whenItCameBeforeThePass() {
            final EmbeddedChannel channel = onExecutor();
            final OutboundQueue queue = OutboundQueue.of(channel);
            queue.send(frame(1));
            queue.send(frame(2));

            handoff.open();
            queue.send(frame(3), handoff);
            handoff.wake();
            executor.runAll();

            assertThat(readPayloads(channel, 3)).containsExactly(1, 2, 3);
            channel.finishAndReleaseAll();
        }

        @Test
        void send_shouldWakeAtOnce_whenTheHandoffIsClosed() {
            final EmbeddedChannel channel = onExecutor();

            OutboundQueue.of(channel).send(frame(1), handoff);

            assertThat(executor.immediate()).isEqualTo(1);
            executor.runAll();
            channel.finishAndReleaseAll();
        }

        @Test
        void sendAndClose_shouldKeepTheOrderOfTheBatch_andSendNothingBehindIt() {
            final EmbeddedChannel channel = onExecutor();
            final OutboundQueue queue = OutboundQueue.of(channel);
            final ByteBuf late = frame(3);
            handoff.open();

            queue.send(frame(1), handoff);
            queue.sendAndClose(frame(2), handoff);
            queue.send(late, handoff);
            handoff.wake();
            executor.runAll();

            assertThat(readPayloads(channel, 2)).containsExactly(1, 2);
            assertThat(channel.outboundMessages()).isEmpty();
            assertThat(late.refCnt()).isZero();
            channel.runPendingTasks();
            assertThat(channel.isOpen()).isFalse();
            channel.finishAndReleaseAll();
        }

        @Test
        void send_shouldStopInTheMiddleOfTheBatch_whenTheOutboundLimitIsPassed() {
            // The socket takes nothing, so what is written stays with the channel.
            final EmbeddedChannel channel = TestChannels.embedded(new ChannelOutboundHandlerAdapter() {
                @Override
                public void flush(ChannelHandlerContext ctx) {}
            });
            final NetworkProperties properties = NetworkProperties.defaults().toBuilder()
                    .outboundLimit(DataSize.ofBytes(OutboundBuffer.FULL))
                    .build();
            channel.pipeline()
                    .addLast(executor, new OutboundQueue(FrameCipher.NONE, properties, metrics))
                    .addLast(TailExceptionHandler.INSTANCE);
            final OutboundQueue queue = OutboundQueue.of(channel);
            final List<ByteBuf> frames = new ArrayList<>();
            handoff.open();
            for (int i = 0; i < 4; i++) {
                frames.add(Frames.allocate(UnpooledByteBufAllocator.DEFAULT, OutboundBuffer.FULL)
                        .writeZero(OutboundBuffer.FULL));
                queue.send(frames.getLast(), handoff);
            }

            handoff.wake();
            executor.runAll();

            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.OUTBOUND_LIMIT);
            assertThat(frames).allSatisfy(frame -> assertThat(frame.refCnt()).isZero());
            assertThat(registry.get("l2nx.network.dropped")
                            .tag("reason", "closed")
                            .counter()
                            .count())
                    .as("those behind the limit")
                    .isEqualTo(3.0);
            channel.finishAndReleaseAll();
        }

        @Test
        void wake_shouldCloseTheConnectionsOfTheBatch_whenTheEventLoopStandsStill() {
            final OutboundHandoff limited = new OutboundHandoff(10);
            final EmbeddedChannel behind = onExecutor();
            final EmbeddedChannel silent = onExecutor();
            final List<ByteBuf> frames = List.of(frame(1), frame(2));

            for (ByteBuf frame : frames) {
                limited.open();
                OutboundQueue.of(behind).send(frame, limited);
                limited.wake();
            }

            assertThat(executor.pending()).as("the first batch").isGreaterThanOrEqualTo(1);
            assertThat(frames.get(1).refCnt()).isZero();
            assertThat(Connections.closeReason(behind)).isEqualTo(CloseReason.OUTBOUND_LIMIT);
            assertThat(OutboundQueue.of(silent).isClosing())
                    .as("it lost nothing")
                    .isFalse();
            executor.runAll();
            assertThat(frames.getFirst().refCnt()).isZero();
            assertThat(registry.get("l2nx.network.outbound.backlog").gauge().value())
                    .isZero();
            behind.finishAndReleaseAll();
            silent.finishAndReleaseAll();
        }

        @Test
        void send_shouldCountASharedFrameOnce_andKeepTheOrderOfEachConnection() {
            final EmbeddedChannel first = onExecutor();
            final EmbeddedChannel second = onExecutor();
            final OutboundGroup both = new OutboundGroup(List.of(OutboundQueue.of(first), OutboundQueue.of(second)));
            final ByteBuf shared = frame(2);
            handoff.open();

            OutboundQueue.of(first).send(frame(1), handoff);
            both.send(shared, handoff);
            OutboundQueue.of(first).send(frame(3), handoff);
            handoff.wake();

            assertThat(registry.get("l2nx.network.outbound.backlog").gauge().value())
                    .isEqualTo(3.0 * (Frames.HEADER + Integer.BYTES));
            executor.runAll();
            assertThat(readPayloads(first, 3)).containsExactly(1, 2, 3);
            assertThat(readPayloads(second, 1)).containsExactly(2);
            assertThat(shared.refCnt()).isZero();
            first.finishAndReleaseAll();
            second.finishAndReleaseAll();
        }

        @Test
        void send_shouldReachTheOthersOfAGroup_whenOneOfThemHasClosed() {
            final EmbeddedChannel gone = onExecutor();
            final EmbeddedChannel other = onExecutor();
            final OutboundGroup both = new OutboundGroup(List.of(OutboundQueue.of(gone), OutboundQueue.of(other)));
            final ByteBuf shared = frame(1);
            handoff.open();
            OutboundQueue.of(gone).closeBehind(handoff);

            both.send(shared, handoff);
            handoff.wake();
            executor.runAll();

            assertThat(readPayloads(other, 1)).containsExactly(1);
            assertThat(gone.isOpen()).isFalse();
            assertThat(shared.refCnt()).isZero();
            gone.finishAndReleaseAll();
            other.finishAndReleaseAll();
        }

        @Test
        void wake_shouldDeliverABatchOverTheLimit_whenTheEventLoopIsNotBehind() {
            final OutboundHandoff limited = new OutboundHandoff(1);
            final EmbeddedChannel channel = onExecutor();
            limited.open();

            OutboundQueue.of(channel).send(frame(1), limited);
            limited.wake();
            executor.runAll();

            assertThat(readPayloads(channel, 1)).containsExactly(1);
            assertThat(channel.isOpen()).isTrue();
            channel.finishAndReleaseAll();
        }

        @Test
        void closeBehind_shouldSendWhatThePassHasSent_thenClose() {
            final EmbeddedChannel channel = onExecutor();
            final OutboundQueue queue = OutboundQueue.of(channel);
            handoff.open();

            queue.send(frame(1), handoff);
            queue.closeBehind(handoff);
            handoff.wake();
            executor.runAll();

            assertThat(readPayloads(channel, 1)).containsExactly(1);
            channel.runPendingTasks();
            assertThat(channel.isOpen()).isFalse();
            channel.finishAndReleaseAll();
        }

        @Test
        void wake_shouldServeTheOthersAndTheNextBatch_whenOneConnectionFails() {
            final EmbeddedChannel other = onExecutor();
            final OutboundBatch.Receiver failing = mock(OutboundBatch.Receiver.class);
            when(failing.watch(any())).thenReturn(new SimpleMeterRegistry().counter("handoffs"));
            when(failing.receive(any(), anyBoolean())).thenThrow(new IllegalStateException("broken"));
            final ByteBuf lost = frame(1);

            for (int value = 2; value <= 3; value++) {
                handoff.open();
                handoff.add(executor, new OutboundBatch.Receiver[] {failing}, 1, lost.retain(), false);
                OutboundQueue.of(other).send(frame(value), handoff);
                handoff.wake();
                executor.runAll();
            }

            assertThat(readPayloads(other, 2)).containsExactly(2, 3);
            verify(failing, times(2)).frameLost(CloseReason.ERROR);
            assertThat(lost.refCnt()).isEqualTo(1);
            lost.release();
            other.finishAndReleaseAll();
        }

        @Test
        void wake_shouldKeepTheOrderOfThePasses_whenOneWakeUpServesBoth() {
            final RecordingExecutor waker = new RecordingExecutor();
            handoff.wakeOn(waker);
            final EmbeddedChannel channel = onExecutor();
            for (int value = 1; value <= 2; value++) {
                handoff.open();
                OutboundQueue.of(channel).send(frame(value), handoff);
                handoff.wake();
            }

            waker.runAll();
            assertThat(executor.immediate()).isEqualTo(1);
            executor.runAll();

            assertThat(readPayloads(channel, 2)).containsExactly(1, 2);
            channel.finishAndReleaseAll();
        }

        @Test
        void wake_shouldReleaseTheFrame_whenTheEventLoopRejectsTheBatch() {
            final EmbeddedChannel channel = onExecutor();
            final ByteBuf frame = frame(1);
            executor.shutDown();
            executor.reject();
            handoff.open();

            OutboundQueue.of(channel).send(frame, handoff);
            handoff.wake();
            executor.terminate();

            assertThat(frame.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void wake_shouldReleaseTheFrame_whenTheChannelClosesBeforeTheBatchRuns() {
            final EmbeddedChannel channel = onExecutor();
            final ByteBuf frame = frame(1);
            handoff.open();
            OutboundQueue.of(channel).send(frame, handoff);

            channel.pipeline().close();
            handoff.wake();
            executor.runAll();

            assertThat(frame.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void wake_shouldReleaseTheFrame_whenTheEventLoopTerminatesWithTheBatchDropped() {
            final EmbeddedChannel channel = onExecutor();
            final ByteBuf frame = frame(1);
            executor.shutDown();
            handoff.open();

            OutboundQueue.of(channel).send(frame, handoff);
            handoff.wake();
            executor.terminate();

            assertThat(frame.refCnt()).isZero();
            channel.finishAndReleaseAll();
        }

        @Test
        void wake_shouldCountEachTaskHandedToTheEventLoop() {
            final EmbeddedChannel channel = onExecutor();
            final OutboundQueue queue = OutboundQueue.of(channel);
            handoff.open();
            queue.send(frame(1), handoff);
            handoff.wake();
            executor.runAll();

            queue.send(frame(2));
            executor.runAll();

            assertThat(registry.get("l2nx.network.outbound.handoffs")
                            .tag("group", "io")
                            .counter()
                            .count())
                    .isEqualTo(2.0);
            channel.finishAndReleaseAll();
        }

        private EmbeddedChannel onExecutor() {
            final EmbeddedChannel channel = TestChannels.embedded(flushes);
            channel.pipeline()
                    .addLast(executor, new OutboundQueue(FrameCipher.NONE, NetworkProperties.defaults(), metrics));
            return channel;
        }
    }

    private static void spendFlushRate(EmbeddedChannel channel) {
        for (int i = 0; i < OutboundBuffer.FLUSH_BURST; i++) {
            OutboundQueue.of(channel).send(frame(0));
            channel.runPendingTasks();
        }
        channel.releaseOutbound();
    }

    private EmbeddedChannel channel(NetworkProperties properties) {
        return TestChannels.embedded(
                flushes, new OutboundQueue(FrameCipher.NONE, properties, metrics), TailExceptionHandler.INSTANCE);
    }

    private static ByteBuf frame(int value) {
        return Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 4).writeIntLE(value);
    }

    private static List<Integer> readPayloads(EmbeddedChannel channel, int count) {
        final List<Integer> payloads = new ArrayList<>();
        while (payloads.size() < count) {
            final ByteBuf written = channel.readOutbound();
            while (written.isReadable()) {
                assertThat(written.readUnsignedShortLE()).isEqualTo(Frames.HEADER + Integer.BYTES);
                payloads.add(written.readIntLE());
            }
            written.release();
        }
        return payloads;
    }

    private static final class HeldWrites extends ChannelOutboundHandlerAdapter {
        private final List<ChannelPromise> promises = new ArrayList<>();

        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
            ((ByteBuf) msg).release();
            promises.add(promise);
        }

        private void complete() {
            promises.forEach(ChannelPromise::trySuccess);
        }
    }

    private static final class FailingCipher implements FrameCipher {
        @Override
        public int encryptedLength(int payloadLength) {
            return payloadLength;
        }

        @Override
        public void encrypt(ByteBuf buf, int index, int payloadLength) {
            throw new OutOfMemoryError("test");
        }

        @Override
        public boolean decrypt(ByteBuf buf, int index, int length) {
            return true;
        }
    }

    @ChannelHandler.Sharable
    private static final class FlushCounter extends ChannelOutboundHandlerAdapter {
        private int count;

        @Override
        public void flush(ChannelHandlerContext ctx) {
            count++;
            ctx.flush();
        }
    }
}
