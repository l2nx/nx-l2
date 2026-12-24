/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.network.channel.CloseReason;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.util.concurrent.DefaultEventExecutor;
import io.netty.util.concurrent.EventExecutor;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.Test;

/** The world loop takes members out and puts others in while the event loop reads who gets an earlier frame. */
class OutboundGroupConcurrencyTest {
    private static final int PASSES = 5_000;
    private static final int VIEWERS = 40;
    /** Now and then the event loop has read everything, and the array is changed in place. */
    private static final int CATCHES_UP = 5;

    private final EventExecutor eventLoop = new DefaultEventExecutor();

    @AfterEach
    void stop() {
        eventLoop.shutdownGracefully(0, 1, TimeUnit.SECONDS);
    }

    @RepeatedTest(10)
    void send_shouldReachThoseWhoWereMembersThen_whoeverComesAndGoesWhileTheEventLoopReads(RepetitionInfo repetition)
            throws Exception {
        final Random random = new Random(repetition.getCurrentRepetition());
        final List<Viewer> away = new ArrayList<>();
        for (int i = 0; i < VIEWERS; i++) {
            away.add(new Viewer());
        }
        final List<Viewer> all = List.copyOf(away);
        // Beside the group, in the same order: it is asked for an index.
        final List<Viewer> members = new ArrayList<>(List.of(away.removeLast()));
        final OutboundGroup group = new OutboundGroup(eventLoop, members.getFirst());
        final OutboundHandoff handoff = new OutboundHandoff();

        for (int frame = 0; frame < PASSES; frame++) {
            handoff.open();
            for (Viewer member : members) {
                member.expected.add(frame);
            }
            group.send(Unpooled.buffer().writeInt(frame), handoff);
            handoff.wake();
            if (random.nextInt(CATCHES_UP) == 0) {
                eventLoop.submit(() -> {}).sync();
            }
            for (int change = random.nextInt(4); change > 0; change--) {
                if (members.size() > 1 && (away.isEmpty() || random.nextBoolean())) {
                    final int index = random.nextInt(members.size());
                    group.remove(index);
                    away.add(members.get(index));
                    members.set(index, members.getLast());
                    members.removeLast();
                } else {
                    final Viewer comes = away.remove(random.nextInt(away.size()));
                    group.add(comes);
                    members.add(comes);
                }
            }
        }
        eventLoop.submit(() -> {}).sync();

        assertThat(all).allSatisfy(viewer -> assertThat(viewer.received).isEqualTo(viewer.expected));
    }

    /** The event loop stands in the middle of the array while one of those behind leaves. */
    @Test
    void remove_shouldLeaveTheArrayAlone_whileTheEventLoopIsInTheMiddleOfIt() throws Exception {
        final CountDownLatch reads = new CountDownLatch(1);
        final CountDownLatch goesOn = new CountDownLatch(1);
        final Viewer first = new Viewer() {
            @Override
            public boolean receive(ByteBuf frame, boolean last) {
                reads.countDown();
                try {
                    goesOn.await();
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                return super.receive(frame, last);
            }
        };
        final Viewer leaves = new Viewer();
        final Viewer stays = new Viewer();
        final OutboundGroup group = new OutboundGroup(eventLoop, first, leaves, stays);
        final OutboundHandoff handoff = new OutboundHandoff();
        handoff.open();
        group.send(Unpooled.buffer().writeInt(7), handoff);
        handoff.wake();
        assertThat(reads.await(5, TimeUnit.SECONDS)).isTrue();

        group.remove(1);
        goesOn.countDown();
        eventLoop.submit(() -> {}).sync();

        assertThat(List.of(first, leaves, stays))
                .allSatisfy(viewer -> assertThat(viewer.received).containsExactly(7));
    }

    private static class Viewer implements OutboundBatch.Receiver {
        private final List<Integer> expected = new ArrayList<>();
        // Of the event loop until the test has waited for it.
        private final List<Integer> received = new ArrayList<>();

        @Override
        public boolean receive(ByteBuf frame, boolean last) {
            received.add(frame.getInt(0));
            return false;
        }

        @Override
        public void flushReceived() {}

        @Override
        public void frameLost(CloseReason reason) {
            throw new IllegalStateException("A frame was lost: " + reason);
        }

        @Override
        public Counter watch(AtomicLong backlog) {
            return new SimpleMeterRegistry().counter("handoffs");
        }
    }
}
