/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import app.l2nx.engine.core.loop.inbox.InputItem;
import app.l2nx.engine.core.loop.inbox.InputSource;
import app.l2nx.logging.RateLimitedLog;
import java.lang.invoke.VarHandle;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.PriorityQueue;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Whose input runs next. Input of all sources runs in arrival order, at most packets-per-pass of one source per pass, so
 * a flooding client cannot starve the others.
 */
@Slf4j
final class InputTurns {
    private static final Duration LONG_WAIT = Duration.ofSeconds(1);

    private final String loop;
    private final int packetsPerPass;
    private final BiConsumer<Object, Throwable> onFailure;
    private final RateLimitedLog waitLog;
    // Those who have input for the next pass.
    private final ArrayDeque<Turn> ready = new ArrayDeque<>();
    // Those of this pass.
    private final PriorityQueue<Turn> turns = new PriorityQueue<>();
    private boolean stopped;

    InputTurns(String loop, int packetsPerPass, LongSupplier nanoClock, BiConsumer<Object, Throwable> onFailure) {
        this.loop = loop;
        this.packetsPerPass = packetsPerPass;
        this.onFailure = onFailure;
        this.waitLog = new RateLimitedLog(Duration.ofSeconds(10), nanoClock);
    }

    void add(Turn turn) {
        ready.add(turn);
    }

    boolean isEmpty() {
        return ready.isEmpty();
    }

    void begin() {
        for (int i = ready.size(); i > 0; i--) {
            final Turn turn = ready.poll();
            turn.ran = 0;
            turn.order = i;
            try {
                again(turn);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                drop(turn, e);
            }
        }
    }

    Turn poll() {
        return turns.poll();
    }

    void again(Turn turn) {
        final InputSource source = turn.source;
        if (stopped) {
            source.clearSignal();
            return;
        }
        if (source.hasInput()) {
            if (turn.ran >= packetsPerPass) {
                ready.add(turn);
            } else {
                turn.arrive(source.nextArrival());
                turns.add(turn);
            }
            return;
        }
        source.clearSignal();
        // Pairs with the producer's fence before trySignal: either this check sees the item or trySignal sees the
        // cleared flag.
        VarHandle.fullFence();
        if (source.hasInput() && source.trySignal()) {
            ready.add(turn);
        }
    }

    void drop(Turn turn, Throwable failure) {
        onFailure.accept(turn.source, failure);
        clearSignal(turn.source);
    }

    /**
     * For the next pass. Whoever has had a turn in this one goes behind all who wait by now, else a flooding client whose
     * input is older than theirs would take pass after pass.
     *
     * @return how many wait
     */
    int leave(long now, long pass) {
        ready.addAll(turns);
        for (Turn turn : ready) {
            if (turn.ran > 0) {
                turn.served = true;
                turn.servedAt = now;
            } else {
                turn.leftOver = true;
            }
        }
        if (turns.isEmpty()) {
            return 0;
        }
        final int waiting = turns.size();
        final long waited = now - turns.element().place;
        if ((waited > LONG_WAIT.toNanos()) && waitLog.tryAcquire(loop)) {
            log.warn(
                    "Loop {} pass {}: input has waited for {} ms, {} clients wait",
                    loop,
                    pass,
                    LoopMetrics.millis(waited),
                    waiting);
        }
        turns.clear();
        return waiting;
    }

    /** No input runs from now on. */
    void stop() {
        stopped = true;
        // An Error in a pass leaves the sources it did not reach.
        ready.addAll(turns);
        turns.clear();
    }

    void forget() {
        Turn turn;
        while ((turn = ready.poll()) != null) {
            clearSignal(turn.source);
        }
    }

    private void clearSignal(InputSource source) {
        try {
            source.clearSignal();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            onFailure.accept(source, e);
        }
    }

    /** Of one source; it comes through the inbox when the source gets input. */
    @RequiredArgsConstructor(access = AccessLevel.PACKAGE)
    static final class Turn implements Message, Comparable<Turn> {
        private final InputSource source;
        private int ran;
        private int order;
        private long arrival;
        private long place;
        private boolean leftOver;
        private boolean served;
        private long servedAt;

        InputSource source() {
            return source;
        }

        long arrival() {
            return arrival;
        }

        InputItem take() {
            ran++;
            return source.poll();
        }

        private void arrive(long at) {
            arrival = at;
            if (leftOver) {
                // A newer click has taken the place of the one that waits, or its session is closing by now.
                leftOver = false;
            } else {
                place = served && (at - servedAt < 0) ? servedAt : at;
            }
        }

        @Override
        public void execute(Loop loop) {
            throw new IllegalStateException("A turn is taken by the inbox phase, never executed");
        }

        // By difference: monotonic time has an arbitrary origin and may wrap.
        @Override
        public int compareTo(Turn other) {
            final int byPlace = Long.signum(place - other.place);
            if (byPlace != 0) {
                return byPlace;
            }
            // Those served in one pass share a place.
            final int byArrival = Long.signum(arrival - other.arrival);
            return byArrival != 0 ? byArrival : Integer.compare(other.order, order);
        }
    }
}
