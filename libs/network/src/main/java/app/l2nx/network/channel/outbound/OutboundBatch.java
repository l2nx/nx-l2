/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.outbound;

import app.l2nx.network.channel.CloseReason;
import io.micrometer.core.instrument.Counter;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import lombok.extern.slf4j.Slf4j;

/**
 * What one pass of a loop sends through one event loop, in the order of sending. The loop fills it and hands it over;
 * after that the event loop runs it, or whoever learns that it never will discards it.
 */
@Slf4j
final class OutboundBatch implements Runnable {
    interface Receiver {
        /**
         * On the event loop. Only reads the frame.
         *
         * @param last the connection closes behind it
         * @return true for the first frame since {@link #flushReceived}
         */
        boolean receive(ByteBuf frame, boolean last);

        void flushReceived();

        /** A frame was lost on the way, so the client no longer sees what the server believes it does. */
        void frameLost(CloseReason reason);

        /**
         * Shows the bytes that wait for the event loop of this connection.
         *
         * @return the counter of tasks handed to that event loop
         */
        Counter watch(AtomicLong backlog);
    }

    /** Apart from its batch: whoever asks it long after keeps none of the frames. */
    static final class Reading implements BooleanSupplier {
        private volatile boolean over;

        /** @return whether the event loop has read this batch, and with it all before */
        @Override
        public boolean getAsBoolean() {
            return over;
        }
    }

    private final Reading reading = new Reading();
    // Bytes handed to the event loop and not yet spread.
    private final AtomicLong backlog;
    private ByteBuf[] frames;
    // Who gets the frame of the same index: so many from the start of the array, which may go on behind them.
    private Receiver[][] receivers;
    private int[] counts;
    private boolean[] last;
    private int size;
    private long bytes;

    OutboundBatch(int capacity, AtomicLong backlog) {
        this.backlog = backlog;
        frames = new ByteBuf[capacity];
        receivers = new Receiver[capacity][];
        counts = new int[capacity];
        last = new boolean[capacity];
    }

    /**
     * Takes over the reference to the frame.
     *
     * @param to connections of this event loop; read later, so the first {@code count} of them stay as they are until {@link #reading} is over
     */
    void add(Receiver[] to, int count, ByteBuf frame, boolean lastOfConnection) {
        if (size == frames.length) {
            final int capacity = size * 2;
            frames = Arrays.copyOf(frames, capacity);
            receivers = Arrays.copyOf(receivers, capacity);
            counts = Arrays.copyOf(counts, capacity);
            last = Arrays.copyOf(last, capacity);
        }
        frames[size] = frame;
        receivers[size] = to;
        counts[size] = count;
        last[size++] = lastOfConnection;
        bytes += frame.readableBytes();
    }

    Reading reading() {
        return reading;
    }

    int size() {
        return size;
    }

    long bytes() {
        return bytes;
    }

    @Override
    public void run() {
        final List<Receiver> touched = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < counts[i]; j++) {
                final Receiver receiver = receivers[i][j];
                try {
                    if (receiver.receive(frames[i], last[i])) {
                        touched.add(receiver);
                    }
                } catch (RuntimeException | Error e) {
                    failed(receiver, e);
                }
            }
            frames[i].release();
        }
        reading.over = true;
        backlog.addAndGet(-bytes);
        for (Receiver receiver : touched) {
            try {
                receiver.flushReceived();
            } catch (RuntimeException | Error e) {
                failed(receiver, e);
            }
        }
    }

    // One connection must not cost the others their frames.
    private static void failed(Receiver receiver, Throwable failure) {
        log.warn("Problem with a batch of frames, closing the connection", failure);
        receiver.frameLost(CloseReason.ERROR);
    }

    /** Instead of {@link #run}, when the event loop will never run it. */
    void discard() {
        for (int i = 0; i < size; i++) {
            frames[i].release();
        }
        backlog.addAndGet(-bytes);
    }

    /** Instead of {@link #run}, when the event loop is too far behind. The reading does not end: earlier batches still wait for it. */
    void overrun() {
        discard();
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < counts[i]; j++) {
                receivers[i][j].frameLost(CloseReason.OUTBOUND_LIMIT);
            }
        }
    }
}
