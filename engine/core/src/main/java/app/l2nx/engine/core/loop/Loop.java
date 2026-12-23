/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.loop.inbox.Inbox;
import app.l2nx.engine.core.loop.inbox.InputItem;
import app.l2nx.engine.core.loop.inbox.InputSource;
import app.l2nx.engine.core.loop.inbox.Wakeup;
import app.l2nx.engine.core.loop.periodic.PeriodicSchedule;
import app.l2nx.engine.core.loop.periodic.PeriodicSystem;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.loop.timer.TimerEntry;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.engine.core.session.outbound.NetworkHandoff;
import app.l2nx.logging.RateLimitedLog;
import io.micrometer.core.instrument.MeterRegistry;
import java.lang.invoke.VarHandle;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Single-writer event loop of a partition or a global service. {@link #offer}, {@link #offerStartup}, {@link #schedule},
 * {@link #scheduleAtFixedRate}, {@link #execute}, {@link #inLoop} and {@link #checkOwner} may be called from any
 * thread; everything else runs on the owner thread, the loop thread the loop is pinned to.
 */
@Slf4j
public class Loop {
    static final String RANDOM_ALGORITHM = "L64X128MixRandom";

    private static final ThreadLocal<Loop> CURRENT = new ThreadLocal<>();

    static final int SHUTDOWN_DRAIN_PASSES = 1_000;

    // Deadlines are whole game milliseconds: a deadline pass held back this long fires nothing later than its
    // millisecond.
    private static final long DEADLINE_PASS_SPACING_MILLIS = 1;

    private static final Duration VIOLATION_LOG_INTERVAL = Duration.ofMinutes(1);
    private static final Duration LONG_INPUT_WAIT = Duration.ofSeconds(1);
    private static final Duration INPUT_LOG_INTERVAL = Duration.ofSeconds(10);
    // By name: a bridge of game code keeps the name of the check it passes on, and is not the site of a violation.
    private static final Set<String> OWNER_CHECKS = Set.of("checkOwner", "assertOwner");
    private static final StackWalker CALLERS = StackWalker.getInstance();
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    static final long IDLE = 0;

    private static final long NANOS_PER_MILLI = 1_000_000;

    @Getter
    private final String name;

    @Getter
    private final GameClock clock;

    @Getter
    private final long seed;

    private final RandomGenerator random;
    private final EngineProperties settings;
    private final long passMinMillis;
    private final long passBudgetNanos;
    private final long deadlineBudgetNanos;
    private final long inputBudgetNanos;
    private final Inbox<Message> inbox = new Inbox<>();
    private final EnumMap<PassPhase, List<PassHook>> hooks = new EnumMap<>(PassPhase.class);
    private final long[] phaseNanos = new long[PassPhase.values().length];
    private final LoopMetrics metrics;
    private final RateLimitedLog violationLog;
    private final RateLimitedLog inputLog;
    private final TimerQueue gameTimers;
    private final TimerQueue wallTimers;
    private final PeriodicSchedule systems = new PeriodicSchedule();
    private final ArrayDeque<ReadySource> ready = new ArrayDeque<>();
    private final PriorityQueue<ReadySource> turns = new PriorityQueue<>();
    private final Predicate<TimerEntry> deadlineBudgetSpent = this::isDeadlineBudgetSpent;
    private ArrayDeque<Runnable> deferred = new ArrayDeque<>();
    private ArrayDeque<Runnable> spare = new ArrayDeque<>();
    private final List<ShutdownHook> shutdownHooks = new ArrayList<>();
    private final NetworkHandoff networkHandoff = new NetworkHandoff();
    private boolean inputStopped;
    private boolean liveClock;
    private boolean startupPass;
    private boolean stopped;
    private String timersRefused;
    private int refusedTimers;
    // Volatile only for the ownership assertion, which runs on whichever thread calls in.
    private volatile Thread owner;
    // Volatile: the watchdog thread reads it.
    private volatile long runningPassStartNanos = IDLE;

    @Getter
    private long pass;

    /** Game time of the current or last pass; before the first pass, the loop's start. */
    @Getter
    private long passTime;

    @Getter
    private long passWallTime;

    private long passCpuStart;

    // Far enough in the past that pass-min never holds back the first pass.
    private long lastPassStart = Long.MIN_VALUE / 2;
    private int passMessages;
    private int passTimers;
    private int passInput;
    private int waitingSources;
    private long timerNanos;
    private long timerRunStart;
    private Object slowest;
    private long slowestNanos;
    private long itemStart;
    private boolean ownWork;
    private int overdue;
    private boolean behind;
    // Null while nobody waits for it.
    private CatchUp catchUp;

    public Loop(String name, GameClock clock, long seed, EngineProperties settings, MeterRegistry registry) {
        this.name = Objects.requireNonNull(name, "name");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.seed = seed;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.random = RandomGeneratorFactory.of(RANDOM_ALGORITHM).create(seed);
        this.passMinMillis = settings.passMin().toMillis();
        this.passBudgetNanos = settings.passBudget().toNanos();
        this.deadlineBudgetNanos = settings.deadlineBudget().toNanos();
        this.inputBudgetNanos = settings.inputBudget().toNanos();
        this.metrics = new LoopMetrics(registry, name, inbox, this::runningPassStartNanos);
        this.violationLog = new RateLimitedLog(VIOLATION_LOG_INTERVAL, metrics::monotonicTime);
        this.inputLog = new RateLimitedLog(INPUT_LOG_INTERVAL, metrics::monotonicTime);
        final long gameStart = clock.gameMillis();
        final long wallStart = clock.wallMillis();
        this.passTime = gameStart;
        this.passWallTime = wallStart;
        this.gameTimers = new TimerQueue(this::onFailure);
        this.wallTimers = new TimerQueue(this::onFailure);
        log.atInfo()
                .addKeyValue("loop", name)
                .addKeyValue("seed", seed)
                .log("Loop {} started with seed {}", name, seed);
    }

    /** The loop whose pass runs on the calling thread, or {@code null}. */
    public static Loop current() {
        return CURRENT.get();
    }

    /** Any thread. {@code false} once the loop has stopped. */
    public boolean offer(Message message) {
        checkTimersAccepted();
        return inbox.offer(message);
    }

    /** Any thread: the source has input. {@code false} once the loop has stopped. */
    public boolean signal(InputSource source) {
        return inbox.offer(new ReadySource(Objects.requireNonNull(source, "source")));
    }

    /** Startup work runs for minutes: it reads the clock live and is not held to the pass budget. */
    public boolean offerStartup(Message work) {
        checkTimersAccepted();
        return inbox.offer(new StartupWork(Objects.requireNonNull(work, "work")));
    }

    /**
     * Owner thread: tells once when the loop keeps up with its clock again, counted from the next pass. That takes a few
     * passes in a row within the budget and without an overdue timer. A second call takes the place of the first one.
     *
     * @param outcome empty when it does; at the limit what the last pass still lagged by
     */
    public void whenCaughtUp(Duration limit, Consumer<Optional<String>> outcome) {
        checkOwner();
        catchUp = new CatchUp(pass, limit.toNanos(), Objects.requireNonNull(outcome, "outcome"));
    }

    /** Whether somebody still waits for {@link #whenCaughtUp}. */
    public boolean isCatchingUp() {
        checkOwner();
        return catchUp != null;
    }

    public boolean inLoop() {
        final Thread pinned = owner;
        return pinned != null ? pinned == Thread.currentThread() : CURRENT.get() == this;
    }

    /** Always on, unlike {@link #assertOwner}: game state has no locks, so a second writer corrupts it silently. */
    public void checkOwner() {
        if (inLoop()) {
            return;
        }
        metrics.ownershipViolation();
        final String site = callSite();
        final IllegalStateException violation = new IllegalStateException("State of loop " + name
                + " touched from thread " + Thread.currentThread().getName() + " at " + site);
        if (violationLog.tryAcquire(site)) {
            log.atError()
                    .addKeyValue("loop", name)
                    .setCause(violation)
                    .log("Ownership violation of loop {} at {}", name, site);
        }
        throw violation;
    }

    public long gameNow() {
        assertOwner();
        return liveClock ? Math.max(passTime, clock.gameMillis()) : passTime;
    }

    public long wallNow() {
        assertOwner();
        return liveClock ? clock.wallMillis() : passWallTime;
    }

    /** From another thread the delay counts from the pass that applies the request: game time is the loop's to read. */
    public ScheduledFuture<Void> schedule(Runnable task, long delay, TimeUnit unit) {
        return arm(new ScheduledTask(this, Objects.requireNonNull(task, "task"), delayMillis(delay, unit), 0));
    }

    public ScheduledFuture<Void> scheduleAtFixedRate(Runnable task, long initialDelay, long period, TimeUnit unit) {
        final long periodMillis = unit.toMillis(period);
        if (periodMillis < 1) {
            throw new IllegalArgumentException("Period of a loop task must be at least 1 ms: " + period + " " + unit);
        }
        return arm(new ScheduledTask(
                this, Objects.requireNonNull(task, "task"), delayMillis(initialDelay, unit), periodMillis));
    }

    /**
     * Until {@link #acceptTimers()}, scheduling or offering work from the loop thread throws with {@code reason}: work
     * that must leave no task behind (a staged script load) fails at the call. Other threads schedule as usual.
     */
    public void refuseTimers(String reason) {
        assertOwner();
        timersRefused = Objects.requireNonNull(reason, "reason");
        refusedTimers = 0;
    }

    /** @return how many tasks were refused, counting those whose exception the caller's code swallowed */
    public int acceptTimers() {
        assertOwner();
        timersRefused = null;
        return refusedTimers;
    }

    /** Runs in the next pass, never the current one, so chains of such tasks do not count against the trigger depth. */
    public void execute(Runnable task) {
        if (!offer(new Execution(Objects.requireNonNull(task, "task")))) {
            throw new RejectedExecutionException("Loop " + name + " has stopped");
        }
        if (inLoop()) {
            ownWork = true;
        }
    }

    public RandomGenerator random() {
        assertOwner();
        return random;
    }

    public TimerQueue timers(TimeBase base) {
        assertOwner();
        return base == TimeBase.GAME ? gameTimers : wallTimers;
    }

    /** The first run is one cadence after the pass time, not a live clock read, so it is deterministic. */
    public void addSystem(String name, Duration cadence, PeriodicSystem system) {
        assertOwner();
        systems.add(name, cadence, system, gameNow(), metrics);
    }

    /** Work of the same pass, run in the side-effect phase. */
    public void defer(Runnable work) {
        assertOwner();
        deferred.add(Objects.requireNonNull(work, "work"));
    }

    public void addShutdownHook(ShutdownHook hook) {
        assertOwner();
        shutdownHooks.add(Objects.requireNonNull(hook, "hook"));
    }

    public void addHook(PassPhase phase, PassHook hook) {
        assertOwner();
        if (phase != PassPhase.SIDE_EFFECTS && phase != PassPhase.REPLICATION && phase != PassPhase.FLUSH) {
            throw new IllegalArgumentException(
                    "Hooks run only in the side-effect, replication and flush phases: " + phase);
        }
        hooks.computeIfAbsent(phase, key -> new ArrayList<>()).add(Objects.requireNonNull(hook, "hook"));
    }

    /**
     * Owner thread. Open only while a live pass runs its phases; outside one, wakes the event loops at once.
     */
    public NetworkHandoff networkHandoff() {
        return networkHandoff;
    }

    public final void runPass(long now) {
        assertOwner();
        if (now < passTime) {
            throw new IllegalArgumentException(
                    "Pass time of loop " + name + " went back from " + passTime + " to " + now);
        }
        runCurrent(now, true);
    }

    protected final void assertOwner() {
        assert owner == null || owner == Thread.currentThread()
                : "Loop " + name + " is owned by " + owner.getName() + ", called from "
                        + Thread.currentThread().getName();
    }

    /** Game time of the earliest pending work; {@link Long#MIN_VALUE} when work is pending now. */
    long nextWorkAt() {
        return hasQueuedWork() ? Long.MIN_VALUE : nextDeadlineAt();
    }

    /** Of the budget of the running pass, below zero once it is spent: what may wait for the next pass asks here. */
    public long passNanosLeft() {
        checkOwner();
        return passBudgetNanos - (metrics.monotonicTime() - runningPassStartNanos);
    }

    /** Whether timers were late in the last pass: work that can wait should ask for less. */
    public boolean isBehind() {
        checkOwner();
        return behind;
    }

    /** Any thread: monotonic start of the running pass or hook; {@code 0} between them and in a startup pass. */
    long runningPassStartNanos() {
        return runningPassStartNanos;
    }

    /** Any thread: how long the running pass or shutdown hook has run; zero between them and in a startup pass. */
    public Duration runningPassTime() {
        final long start = runningPassStartNanos;
        return start == IDLE ? Duration.ZERO : Duration.ofNanos(metrics.monotonicTime() - start);
    }

    /** Any thread, once the loop is pinned: an exception carrying the loop thread's current stack, for a log. */
    public IllegalStateException stack(String message) {
        final IllegalStateException stack = new IllegalStateException(message);
        stack.setStackTrace(owner.getStackTrace());
        return stack;
    }

    long passGate() {
        return lastPassStart + passMinMillis;
    }

    /**
     * Queued work waits for the pass-min gate; a deadline or the loop's own follow-up takes it along earlier, yet no
     * sooner than 1 ms after the last pass started, so re-armed timers cannot run passes back to back.
     */
    long nextPassAt(long now) {
        assertOwner();
        final boolean queued = hasQueuedWork();
        final long gate = passGate();
        if (queued && gate <= now) {
            return gate;
        }
        final long deadline =
                Math.max(isBusy() ? Long.MIN_VALUE : nextDeadlineAt(), lastPassStart + DEADLINE_PASS_SPACING_MILLIS);
        return queued ? Math.min(deadline, gate) : deadline;
    }

    /** An {@link Error} in a stage skips none of the later ones: the hooks save players. */
    final void shutdown() {
        assertOwner();
        inputStopped = true;
        // An Error in a pass leaves the sources it did not reach.
        ready.addAll(turns);
        turns.clear();
        Throwable failure = runStage(null, () -> drain("before the shutdown hooks"));
        for (ShutdownHook hook : shutdownHooks) {
            failure = runStage(failure, () -> runShutdownHook(hook));
        }
        failure = runStage(failure, () -> drain("after the shutdown hooks"));
        inbox.terminate();
        failure = runStage(failure, () -> drain("of offers accepted while the inbox terminated"));
        ReadySource turn;
        while ((turn = ready.poll()) != null) {
            clearSignal(turn.source);
        }
        failure = runStage(failure, this::cancelPendingTasks);
        switch (failure) {
            case null -> {}
            case Error error -> throw error;
            case RuntimeException exception -> throw exception;
            default -> throw new IllegalStateException("Shutdown of loop " + name + " failed", failure);
        }
    }

    final void close() {
        metrics.close();
    }

    final void bind(Thread thread, Wakeup wakeup) {
        if (owner != null) {
            throw new IllegalStateException("Loop " + name + " is already pinned to " + owner.getName());
        }
        owner = Objects.requireNonNull(thread, "thread");
        inbox.wakeup(wakeup);
    }

    /**
     * A stop is the stopping flag, never an interrupt: one left set ends every park at once, and blocking IO in a
     * shutdown hook fails on it, NIO closing its channel.
     */
    static void clearInterrupt(String when) {
        if (Thread.interrupted()) {
            log.warn(
                    "Loop thread {} was interrupted {}; the interrupt is cleared",
                    Thread.currentThread().getName(),
                    when);
        }
    }

    static String breakdown(long[] phaseNanos) {
        final StringJoiner joiner = new StringJoiner(", ");
        for (PassPhase phase : PassPhase.values()) {
            joiner.add(phase.tag() + " " + LoopMetrics.millis(phaseNanos[phase.ordinal()]) + " ms");
        }
        return joiner.toString();
    }

    private static String callSite() {
        return CALLERS.walk(frames -> frames.skip(1)
                .dropWhile(frame -> OWNER_CHECKS.contains(frame.getMethodName()))
                .findFirst()
                .map(frame -> frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber())
                .orElse("unknown"));
    }

    private static long delayMillis(long delay, TimeUnit unit) {
        return Math.max(0, unit.toMillis(delay));
    }

    private ScheduledTask arm(ScheduledTask scheduled) {
        checkTimersAccepted();
        if (inLoop() && !stopped) {
            scheduled.arm();
        } else if (!offer(new ArmTask(scheduled))) {
            throw new RejectedExecutionException("Loop " + name + " has stopped");
        }
        return scheduled;
    }

    private void checkTimersAccepted() {
        if (inLoop() && (timersRefused != null)) {
            refusedTimers++;
            throw new IllegalStateException("No task may be scheduled now: " + timersRefused);
        }
    }

    private boolean hasQueuedWork() {
        return !inbox.isEmpty() || !ready.isEmpty() || !deferred.isEmpty();
    }

    // Who waits for the loop to catch up needs passes, though nothing may be due.
    private boolean isBusy() {
        return ownWork || (catchUp != null);
    }

    private long nextDeadlineAt() {
        final long at = Math.min(gameTimers.nextDeadline(), systems.nextDue());
        final long wallDeadline = wallTimers.nextDeadline();
        return wallDeadline == Long.MAX_VALUE ? at : Math.min(at, clock.gameMillisAtWall(wallDeadline));
    }

    private void runCurrent(long now, boolean simulate) {
        final Loop previous = bindCurrent();
        watchFromNow();
        if (simulate) {
            networkHandoff.open();
        }
        try {
            runPhases(now, simulate);
        } catch (Throwable e) {
            // A phase that failed, even with an Error, must not strand the drains deferred before it.
            wakeAfter(e);
            throw e;
        } finally {
            runningPassStartNanos = IDLE;
            restoreCurrent(previous);
        }
    }

    private void wakeAfter(Throwable failure) {
        try {
            networkHandoff.wake();
        } catch (Throwable e) {
            failure.addSuppressed(e);
        }
    }

    private void watchFromNow() {
        final long start = metrics.monotonicTime();
        runningPassStartNanos = start == IDLE ? IDLE + 1 : start;
    }

    private Loop bindCurrent() {
        final Loop previous = CURRENT.get();
        CURRENT.set(this);
        return previous;
    }

    private static void restoreCurrent(Loop previous) {
        if (previous == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(previous);
        }
    }

    private void runPhases(long now, boolean simulate) {
        final long wallNow = clock.wallMillis();
        pass++;
        passTime = now;
        passWallTime = wallNow;
        lastPassStart = now;
        passMessages = 0;
        passTimers = 0;
        passInput = 0;
        waitingSources = 0;
        behind = overdue > 0;
        overdue = 0;
        timerNanos = 0;
        ownWork = false;
        slowest = null;
        slowestNanos = 0;
        systems.beginPass();
        Arrays.fill(phaseNanos, 0);
        passCpuStart = THREADS.getCurrentThreadCpuTime();
        final long start = metrics.monotonicTime();
        long mark = start;
        runInbox(now, start, simulate);
        // The timers fired ahead of input are the deadlines phase's time.
        final long inboxTimerNanos = timerNanos;
        mark = endPhase(PassPhase.INBOX, mark + inboxTimerNanos);
        if (simulate) {
            // Both queues run whatever the budget: each fires at least one due timer, so neither starves the other.
            fireTimers(gameTimers, now, now);
            fireTimers(wallTimers, wallNow, wallNow);
            overdue = gameTimers.takeOverdue() + wallTimers.takeOverdue();
            metrics.overdue(overdue);
            mark = endPhase(PassPhase.DEADLINES, mark - inboxTimerNanos);
            systems.runDue(this, now, metrics, this::onFailure);
            mark = endPhase(PassPhase.SYSTEMS, mark);
        }
        runSideEffects(now);
        mark = endPhase(PassPhase.SIDE_EFFECTS, mark);
        runHooks(PassPhase.REPLICATION, now);
        mark = endPhase(PassPhase.REPLICATION, mark);
        runHooks(PassPhase.FLUSH, now);
        networkHandoff.wake();
        endPhase(PassPhase.FLUSH, mark);
        final long end = metrics.monotonicTime();
        completePass(end - start);
        followCatchUp(end, end - start);
    }

    private static Throwable runStage(Throwable failure, Runnable stage) {
        try {
            stage.run();
        } catch (Throwable e) {
            if (failure == null) {
                return e;
            }
            failure.addSuppressed(e);
        }
        return failure;
    }

    private void runShutdownHook(ShutdownHook hook) {
        clearInterrupt("before a shutdown hook");
        final Loop previous = bindCurrent();
        watchFromNow();
        try {
            hook.onShutdown(this);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Shutdown hook {} of loop {} failed", hook, name, e);
        } finally {
            runningPassStartNanos = IDLE;
            restoreCurrent(previous);
        }
    }

    /**
     * As Netty on termination: nothing runs pending tasks, so a waiter in {@code get()} would block for good. Anything
     * else still in the inbox is dropped: the drain gave up before it.
     */
    private void cancelPendingTasks() {
        stopped = true;
        gameTimers.forEach(entry -> {
            if (entry.getSpec().handler() instanceof ScheduledTask task) {
                task.cancelOnStop();
            }
        });
        int dropped = 0;
        Message message;
        while ((message = inbox.poll()) != null) {
            if (message instanceof ArmTask(ScheduledTask task)) {
                task.cancelOnStop();
            } else {
                dropped++;
            }
        }
        // The log is the only trace: a counter would go with the loop's meters before any scrape sees it.
        if (dropped > 0) {
            log.warn("Loop {} dropped {} messages left in its inbox at stop", name, dropped);
        }
    }

    private void drain(String stage) {
        int passes = 0;
        while (!inbox.isEmpty() || !deferred.isEmpty()) {
            if (passes++ == SHUTDOWN_DRAIN_PASSES) {
                log.warn(
                        "Loop {} stopped the drain {} after {} passes: {} messages and {} deferred items left",
                        name,
                        stage,
                        SHUTDOWN_DRAIN_PASSES,
                        inbox.size(),
                        deferred.size());
                return;
            }
            clearInterrupt("before a shutdown drain pass");
            runCurrent(Math.max(passTime, clock.gameMillis()), false);
        }
    }

    private void fireTimers(TimerQueue queue, long until, long now) {
        if (queue.nextDeadline() > until) {
            return;
        }
        timerRunStart = metrics.monotonicTime();
        itemStart = timerRunStart;
        passTimers += queue.runDue(this, until, now, now - passMinMillis, deadlineBudgetSpent);
        timerNanos += metrics.monotonicTime() - timerRunStart;
    }

    private boolean isDeadlineBudgetSpent(TimerEntry fired) {
        ended(fired);
        return timerNanos + itemStart - timerRunStart >= deadlineBudgetNanos;
    }

    private void ended(Object item) {
        final long now = metrics.monotonicTime();
        if (now - itemStart > slowestNanos) {
            slowestNanos = now - itemStart;
            slowest = item;
        }
        itemStart = now;
    }

    private void runInbox(long now, long start, boolean simulate) {
        // Only what is queued now, so producers cannot keep the pass in this phase.
        final int limit = inbox.size();
        itemStart = start;
        for (int i = 0; i < limit; i++) {
            final Message message = inbox.poll();
            if (message == null) {
                break;
            }
            if (message instanceof ReadySource source) {
                ready.add(source);
                continue;
            }
            passMessages++;
            try {
                message.execute(this);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                onFailure(PassPhase.INBOX, message, e);
            }
            ended(message);
        }
        for (int i = ready.size(); i > 0; i--) {
            final ReadySource turn = ready.poll();
            turn.ran = 0;
            turn.order = i;
            try {
                nextTurn(turn);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                drop(turn, e);
            }
        }
        final long inputStart = metrics.monotonicTime();
        ReadySource turn;
        while ((turn = turns.poll()) != null) {
            try {
                runInput(turn, now, start, simulate);
                nextTurn(turn);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                drop(turn, e);
            }
            // The timers ahead of an item, the first of the pass, have a budget of their own.
            if (itemStart - inputStart - timerNanos >= inputBudgetNanos) {
                leaveInput();
            }
        }
    }

    /**
     * For the next pass. Whoever has had a turn in this one goes behind all who wait by now, else a flooding client whose
     * input is older than theirs would take pass after pass.
     */
    private void leaveInput() {
        ready.addAll(turns);
        for (ReadySource source : ready) {
            if (source.ran > 0) {
                source.served = true;
                source.servedAt = itemStart;
            } else {
                source.leftOver = true;
            }
        }
        if (turns.isEmpty()) {
            return;
        }
        waitingSources = turns.size();
        final long waited = itemStart - turns.element().place;
        if ((waited > LONG_INPUT_WAIT.toNanos()) && inputLog.tryAcquire(name)) {
            log.warn(
                    "Loop {} pass {}: input has waited for {} ms, {} clients wait",
                    name,
                    pass,
                    LoopMetrics.millis(waited),
                    waitingSources);
        }
        turns.clear();
    }

    /**
     * Input of all sources runs in arrival order, at most packets-per-pass of one source per pass, so a flooding client
     * cannot starve the others, and all of it within input-budget, so a crowd cannot hold up the world.
     */
    private void nextTurn(ReadySource turn) {
        final InputSource source = turn.source;
        if (inputStopped) {
            source.clearSignal();
            return;
        }
        if (source.hasInput()) {
            if (turn.ran >= settings.packetsPerPass()) {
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

    private void drop(ReadySource turn, Throwable failure) {
        onFailure(PassPhase.INBOX, turn.source, failure);
        clearSignal(turn.source);
    }

    private void clearSignal(InputSource source) {
        try {
            source.clearSignal();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            onFailure(PassPhase.INBOX, source, e);
        }
    }

    private void runInput(ReadySource turn, long now, long start, boolean simulate) {
        final InputItem item = turn.source.poll();
        turn.ran++;
        if (item == null) {
            // A closing session, whose end may take its time.
            ended(turn.source);
            return;
        }
        passInput++;
        // Game timers due before this input arrived fire ahead of it, unless the deadline budget is spent.
        if (simulate && timerNanos < deadlineBudgetNanos) {
            final long arrival = now + Math.floorDiv(turn.arrival - start, NANOS_PER_MILLI);
            fireTimers(gameTimers, Math.min(arrival, now), now);
        }
        try {
            item.execute(this);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            onFailure(PassPhase.INBOX, item, e);
        }
        ended(item);
    }

    private void runSideEffects(long now) {
        final int limit = settings.triggerDepth();
        itemStart = metrics.monotonicTime();
        int depth = 0;
        while (true) {
            while (!deferred.isEmpty() && depth < limit) {
                // One generation: work it defers goes to the next generation.
                final ArrayDeque<Runnable> generation = deferred;
                deferred = spare;
                spare = generation;
                Runnable work;
                while ((work = generation.poll()) != null) {
                    try {
                        work.run();
                    } catch (RuntimeException | StackOverflowError | LinkageError e) {
                        onFailure(PassPhase.SIDE_EFFECTS, work, e);
                    }
                    ended(work);
                }
                depth++;
            }
            // Again after work the hooks deferred, so they see what it changed; never twice without work between.
            runHooks(PassPhase.SIDE_EFFECTS, now);
            itemStart = metrics.monotonicTime();
            if (deferred.isEmpty()) {
                return;
            }
            if (depth == limit) {
                metrics.triggerDepthExceeded();
                log.warn(
                        "Loop {} pass {} reached trigger depth {}; {} queued items continue in the next pass",
                        name,
                        pass,
                        limit,
                        deferred.size());
                return;
            }
        }
    }

    private void runHooks(PassPhase phase, long now) {
        final List<PassHook> phaseHooks = hooks.get(phase);
        if (phaseHooks == null) {
            return;
        }
        for (int i = 0; i < phaseHooks.size(); i++) {
            final PassHook hook = phaseHooks.get(i);
            try {
                hook.run(this, now);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                onFailure(phase, hook, e);
            }
        }
    }

    private long endPhase(PassPhase phase, long mark) {
        final long now = metrics.monotonicTime();
        final long nanos = now - mark;
        phaseNanos[phase.ordinal()] = nanos;
        if (!startupPass) {
            metrics.phase(phase, nanos);
        }
        return now;
    }

    private void completePass(long durationNanos) {
        if (startupPass) {
            startupPass = false;
            log.atInfo()
                    .addKeyValue("loop", name)
                    .log(
                            "Loop {} startup pass {} took {} ms: {}",
                            name,
                            pass,
                            LoopMetrics.millis(durationNanos),
                            breakdown(phaseNanos));
            return;
        }
        metrics.pass(
                durationNanos,
                passMessages,
                passInput,
                waitingSources,
                passTimers,
                gameTimers.size() + wallTimers.size());
        if (durationNanos > passBudgetNanos) {
            metrics.overBudget();
            log.warn(
                    "Loop {} pass {} took {} ms, over the {} ms budget: {}; on the CPU {} ms; {}",
                    name,
                    pass,
                    LoopMetrics.millis(durationNanos),
                    settings.passBudget().toMillis(),
                    breakdown(phaseNanos),
                    LoopMetrics.millis(THREADS.getCurrentThreadCpuTime() - passCpuStart),
                    slowestOfThePass());
        }
    }

    private void followCatchUp(long now, long durationNanos) {
        final CatchUp waiting = catchUp;
        if (waiting == null) {
            return;
        }
        final String lag = (durationNanos <= passBudgetNanos) && (overdue == 0)
                ? null
                : "pass %d took %s ms with %d overdue timers; %s"
                        .formatted(pass, LoopMetrics.millis(durationNanos), overdue, slowestOfThePass());
        if (waiting.pass(pass, now, durationNanos, lag) && (catchUp == waiting)) {
            catchUp = null;
        }
    }

    // The class only: the text of a client command holds what players write to each other.
    private String slowestOfThePass() {
        return "slowest system %s ms: %s; slowest task %s ms: %s"
                .formatted(
                        LoopMetrics.millis(systems.slowestNanos()),
                        Objects.requireNonNullElse(systems.slowestName(), "none"),
                        LoopMetrics.millis(slowestNanos),
                        taskName(slowest));
    }

    private static String taskName(Object item) {
        return switch (item) {
            case null -> "none";
            case Execution execution -> taskName(execution.task());
            case InputItem input -> taskName(input.item());
            case TimerEntry entry -> taskName(entry.getSpec().handler());
            case ScheduledTask scheduled -> taskName(scheduled.task());
            default -> item.getClass().getName();
        };
    }

    private void onFailure(PassPhase phase, Object source, Throwable failure) {
        metrics.failure(phase);
        log.error("{} failed in the {} phase of loop {} pass {}", source, phase.tag(), name, pass, failure);
    }

    private record Execution(Runnable task) implements Message {
        @Override
        public void execute(Loop loop) {
            task.run();
        }
    }

    // A record rather than a lambda, so the stop finds the tasks whose arming never ran.
    private record ArmTask(ScheduledTask task) implements Message {
        @Override
        public void execute(Loop loop) {
            task.arm();
        }
    }

    private record StartupWork(Message work) implements Message {
        @Override
        public void execute(Loop loop) {
            loop.runningPassStartNanos = IDLE;
            loop.liveClock = true;
            try {
                work.execute(loop);
            } finally {
                loop.systems.restart(loop.gameNow());
                loop.liveClock = false;
                loop.startupPass = true;
            }
        }
    }

    @RequiredArgsConstructor
    private static final class ReadySource implements Message, Comparable<ReadySource> {
        private final InputSource source;
        private int ran;
        private int order;
        private long arrival;
        private long place;
        private boolean leftOver;
        private boolean served;
        private long servedAt;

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
            throw new IllegalStateException("A ready source is consumed by the inbox phase, never executed");
        }

        // By difference: monotonic time has an arbitrary origin and may wrap.
        @Override
        public int compareTo(ReadySource other) {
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
