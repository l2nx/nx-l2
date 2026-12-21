/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session;

import app.l2nx.engine.core.loop.FailureHandler;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.Message;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.loop.inbox.InputItem;
import app.l2nx.engine.core.loop.inbox.InputSource;
import app.l2nx.engine.core.session.command.CoalescableCommand;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.CommandDispatcher;
import app.l2nx.engine.core.session.command.CommandDispatcher.Dispatch;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.config.NetworkProperties;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;
import java.lang.invoke.VarHandle;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.jctools.queues.atomic.SpscUnboundedAtomicArrayQueue;

/**
 * The IO thread is the single producer, one drain at a time the single consumer. A {@link ContextBound} item's context,
 * and the context a command's handler takes, are checked when the item executes, not when offered. Once closed, only
 * the pending close counts as input, so a close racing an idle session still gets its drain. Once the input is stopped,
 * queued and new input is dropped while the session stays open, so output still reaches the client.
 */
@Slf4j
public final class Session implements InputSource {
    private static final AtomicLong IDS = new AtomicLong();
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private final long id = IDS.incrementAndGet();
    private final int queueLimit;
    private final int perDrain;
    private final SpscUnboundedAtomicArrayQueue<Input> queue;
    private final Bucket failures;
    private final DrainScheduler connectedScheduler;
    private final DrainScheduler authedScheduler;
    private final CommandDispatcher dispatcher;
    private final SessionMetrics metrics;
    private final SessionTransport transport;
    private final BooleanSupplier inputStopped;
    private final Runnable finished;
    private final AtomicBoolean signalled = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean closeHandled = new AtomicBoolean();
    // Drain thread only, like the reads of poll and hasInput.
    private boolean held;
    // Off the queue but not yet run, so the item that is ordered by its arrival is the item that runs.
    private Input pulled;
    private volatile int sizeLimit;
    // Transitions are rare; holding the lock across the notification keeps the transport's view in transition order.
    private final ReentrantLock transitions = new ReentrantLock();
    private volatile SessionState state = SessionState.CONNECTED;
    private volatile DrainScheduler scheduler;
    private volatile Runnable onClosed = () -> {};
    private volatile Object attachment;
    private volatile ClientPort port = ClientPort.DETACHED;

    /**
     * @param failureLimit failed items tolerated within {@code failureWindow}; one more closes the connection
     */
    @Builder(toBuilder = true)
    public record Limits(int queueLimit, int perDrain, int failureLimit, Duration failureWindow) {
        public static Limits of(NetworkProperties properties) {
            final NetworkProperties.DecodeErrorLimit errors = properties.decodeErrorLimit();
            return builder()
                    .queueLimit(properties.inboundQueueLimit())
                    .perDrain(properties.packetsPerDrain())
                    .failureLimit(errors.count())
                    .failureWindow(errors.window())
                    .build();
        }
    }

    /**
     * @param inputStopped once {@code true}, stays so
     * @param finished runs once the close is fully handled, after the closed callback and the move to
     *     {@code DISCONNECTED}, even when the callback fails
     */
    Session(
            Limits limits,
            DrainScheduler connectedScheduler,
            DrainScheduler authedScheduler,
            CommandDispatcher dispatcher,
            SessionMetrics metrics,
            SessionTransport transport,
            TimeMeter time,
            BooleanSupplier inputStopped,
            Runnable finished) {
        queueLimit = limits.queueLimit();
        perDrain = limits.perDrain();
        sizeLimit = queueLimit;
        queue = new SpscUnboundedAtomicArrayQueue<>(limits.queueLimit());
        failures = Bucket.builder()
                .addLimit(limit -> limit.capacity(limits.failureLimit())
                        .refillGreedy(limits.failureLimit(), limits.failureWindow()))
                .withCustomTimePrecision(time)
                .build();
        this.connectedScheduler = connectedScheduler;
        this.authedScheduler = authedScheduler;
        this.scheduler = connectedScheduler;
        this.dispatcher = dispatcher;
        this.metrics = metrics;
        this.transport = transport;
        this.inputStopped = inputStopped;
        this.finished = finished;
    }

    public Input input(Object item) {
        if (!(item instanceof Command) && !(item instanceof Runnable)) {
            throw new IllegalArgumentException("Session input is a command or a legacy packet, not "
                    + item.getClass().getName());
        }
        return new Input(this, item);
    }

    /** IO thread only. {@code false} is a flood and the caller closes the connection. */
    public boolean offer(Input input) {
        if (input.session != this) {
            throw new IllegalArgumentException("Input of session " + input.session.id + " offered to session " + id);
        }
        if (closed.get() || inputStopped.getAsBoolean()) {
            return true;
        }
        return enqueue(input);
    }

    /** Any thread: a command the server addresses to this session. */
    public void offerInternal(Command command) {
        transport.execute(() -> {
            if (!closed.get() && !inputStopped.getAsBoolean() && !enqueue(new Input(this, command))) {
                transport.close(CloseReason.FLOOD);
            }
        });
    }

    private boolean enqueue(Input input) {
        // The queue grows in chunks, so the limit is enforced here.
        if (queue.size() >= sizeLimit) {
            return false;
        }
        input.arrivedAt = metrics.now();
        input.enqueuedAt = input.arrivedAt;
        queue.offer(input);
        metrics.queued(queue.size());
        signal();
        return true;
    }

    // Producer side of the InputSource protocol: the offer is a release store, so the fence orders it before the flag.
    void signal() {
        VarHandle.fullFence();
        if (trySignal()) {
            scheduler.schedule(this);
        }
    }

    public SessionState state() {
        return state;
    }

    /**
     * Once closing, a move is a silent no-op (a handler racing the close must not fail); {@link #close()} owns
     * {@code CLOSING} and {@code DISCONNECTED}.
     */
    public void setState(SessionState next) {
        if ((next == SessionState.CLOSING) || (next == SessionState.DISCONNECTED)) {
            throw new IllegalArgumentException("Session moves to " + next + " only through close()");
        }
        transitions.lock();
        try {
            final SessionState previous = state;
            if ((previous == SessionState.CLOSING) || (previous == SessionState.DISCONNECTED)) {
                return;
            }
            if (!previous.canMoveTo(next)) {
                throw new IllegalStateException("Session cannot move from " + previous + " to " + next);
            }
            state = next;
            if (next == SessionState.AUTHED) {
                scheduler = authedScheduler;
            }
            transport.stateChanged(previous, next);
        } finally {
            transitions.unlock();
        }
    }

    /** Any thread; the drain discards what is still queued and runs the closed callback once. */
    public void close() {
        transitions.lock();
        try {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            final SessionState previous = state;
            state = SessionState.CLOSING;
            transport.stateChanged(previous, SessionState.CLOSING);
        } finally {
            transitions.unlock();
        }
        scheduler.scheduleClose(this);
    }

    public void onClosed(Runnable callback) {
        onClosed = callback;
    }

    /**
     * Drain thread only: hands out no input until {@link #release()}, so input behind a command with a deferred outcome
     * (character loading) runs after it. The queue then ignores the queue limit; only the rate limit bounds it.
     */
    public void hold() {
        held = true;
        sizeLimit = Integer.MAX_VALUE;
    }

    /**
     * Drain thread only: until the backlog queued while held drains, the queue accepts a further queue limit of input.
     */
    public void release() {
        if (!held) {
            return;
        }
        held = false;
        sizeLimit = queue.size() + queueLimit;
        signal();
    }

    public void attach(Object owner) {
        attachment = owner;
    }

    public <T> T attachment(Class<T> type) {
        return type.cast(attachment);
    }

    public ClientPort port() {
        return port;
    }

    public void bindPort(ClientPort port) {
        this.port = port;
    }

    public int queued() {
        return queue.size();
    }

    public long id() {
        return id;
    }

    /**
     * The next item, or {@code null} when the queue is empty, the session is held, its input stopped or it is closing.
     * A run of coalescable commands of one type yields only its latest, timed from the enqueue of the oldest it
     * replaced.
     */
    @Override
    public InputItem poll() {
        if ((held || inputStopped.getAsBoolean()) && !closed.get()) {
            return null;
        }
        if ((sizeLimit != queueLimit) && (queue.size() < queueLimit)) {
            sizeLimit = queueLimit;
        }
        if (closed.get()) {
            finishClose();
            return null;
        }
        final Input input = pull();
        pulled = null;
        return input;
    }

    private Input pull() {
        if (pulled != null) {
            return pulled;
        }
        Input input = queue.poll();
        while ((input != null) && (input.item() instanceof CoalescableCommand) && sameTypeIsNext(input)) {
            final Input latest = queue.poll();
            latest.enqueuedAt = input.enqueuedAt;
            input = latest;
        }
        pulled = input;
        return input;
    }

    /** A pending close has no arrival of its own and takes the present. */
    @Override
    public long nextArrival() {
        final Input next = closed.get() ? null : pull();
        return next == null ? metrics.now() : next.arrivedAt;
    }

    @Override
    public boolean hasInput() {
        return closed.get()
                ? !closeHandled.get()
                : !held && !inputStopped.getAsBoolean() && ((pulled != null) || !queue.isEmpty());
    }

    @Override
    public boolean trySignal() {
        return signalled.compareAndSet(false, true);
    }

    @Override
    public void clearSignal() {
        signalled.set(false);
    }

    void drainOnPool(FailureHandler failureHandler) {
        for (int ran = 0; (ran < perDrain) && (scheduler == connectedScheduler); ran++) {
            final Message input;
            try {
                input = poll();
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                failureHandler.onFailure(PassPhase.INBOX, this, e);
                break;
            }
            if (input == null) {
                break;
            }
            try {
                // Pool items run without a loop; Input ignores the argument.
                input.execute(null);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                failureHandler.onFailure(PassPhase.INBOX, input, e);
            }
        }
        if (hasInput()) {
            // Keeps the signal and queues behind the drains already waiting for a permit.
            scheduler.schedule(this);
            return;
        }
        clearSignal();
        // Pairs with the producer's fence: either this check sees the item or the producer sees the cleared flag.
        VarHandle.fullFence();
        if (hasInput() && trySignal()) {
            scheduler.schedule(this);
        }
    }

    /** Queued items are not drained and the close may stay unhandled. */
    void drainAbandoned() {
        log.warn(
                "Session {} ({}, {} queued) lost its drain: the pool closed before the drain started",
                id,
                state,
                queue.size());
        clearSignal();
    }

    private boolean sameTypeIsNext(Input input) {
        final Input next = queue.peek();
        return (next != null) && (next.item().getClass() == input.item().getClass());
    }

    private void run(Object item, long enqueuedAt) {
        try {
            if ((item instanceof ContextBound bound) && !bound.hasContext()) {
                reject(item, bound.requiredContext());
                return;
            }
            if (item instanceof Command command) {
                switch (dispatcher.resolve(this, command)) {
                    case Dispatch.Ready ready -> metrics.command(command, enqueuedAt, ready.handling());
                    case Dispatch.Rejected rejected -> reject(item, rejected.resolver());
                }
            } else {
                metrics.legacyPacket((Runnable) item, enqueuedAt);
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            itemFailed();
            throw e;
        }
    }

    // An input racing the close is discarded like the rest of the queue, uncounted.
    private void reject(Object item, String context) {
        if (closed.get()) {
            return;
        }
        metrics.rejected(item, context);
        if (log.isDebugEnabled()
                && RATE.tryAcquire("rejected-" + item.getClass().getName())) {
            log.debug("Session {} rejected {}: needs {}", id, item.getClass().getName(), context);
        }
    }

    // A client can make legacy code throw on purpose; each failure is an ERROR line, so their rate is bounded.
    private void itemFailed() {
        if (!failures.tryConsume(1) && !closed.get()) {
            log.warn("Closing session {}: too many failed packets", id);
            transport.close(CloseReason.ERROR);
        }
    }

    Message closeMessage() {
        return new Close(this);
    }

    void finishClose() {
        if (!closeHandled.compareAndSet(false, true)) {
            return;
        }
        queue.clear();
        pulled = null;
        try {
            onClosed.run();
        } finally {
            transitions.lock();
            try {
                state = SessionState.DISCONNECTED;
                transport.stateChanged(SessionState.CLOSING, SessionState.DISCONNECTED);
            } finally {
                transitions.unlock();
                finished.run();
            }
        }
    }

    private record Close(Session session) implements Message {
        @Override
        public void execute(Loop loop) {
            session.finishClose();
        }

        @Override
        public String toString() {
            return "Close[session=" + session.id + "]";
        }
    }

    public static final class Input implements InputItem {
        private final Session session;
        private final Object item;
        // Written by the producer before the queue's release store, read by the consumer after its poll or peek.
        private long arrivedAt;
        // For the latency meter: a coalesced command counts from the oldest it replaced.
        private long enqueuedAt;

        private Input(Session session, Object item) {
            this.session = session;
            this.item = item;
        }

        public Object item() {
            return item;
        }

        @Override
        public long arrivedAt() {
            return arrivedAt;
        }

        @Override
        public void execute(Loop loop) {
            session.run(item, enqueuedAt);
        }

        @Override
        public String toString() {
            return "Input[session=" + session.id + ", item=" + item + "]";
        }
    }
}
