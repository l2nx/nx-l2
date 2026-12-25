/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot;

import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.CreateCharacter;
import app.l2nx.load.bot.intent.EnterWorld;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.Login;
import app.l2nx.load.bot.intent.Logout;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.SelectCharacter;
import app.l2nx.load.bot.intent.SelectServer;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.LoadBotIdentity;
import app.l2nx.load.bot.model.LoadBotState;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.CastStarted;
import app.l2nx.load.bot.observation.ClanShown;
import app.l2nx.load.bot.observation.Died;
import app.l2nx.load.bot.observation.DoorSeen;
import app.l2nx.load.bot.observation.Entered;
import app.l2nx.load.bot.observation.Invited;
import app.l2nx.load.bot.observation.ObjectGone;
import app.l2nx.load.bot.observation.ObjectMoved;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.Observation;
import app.l2nx.load.bot.observation.PartyClosed;
import app.l2nx.load.bot.observation.PartyMemberLeft;
import app.l2nx.load.bot.observation.PartyMemberShown;
import app.l2nx.load.bot.observation.RaiseOffered;
import app.l2nx.load.bot.observation.Revived;
import app.l2nx.load.bot.observation.RunSpeedChanged;
import app.l2nx.load.bot.observation.StatusChanged;
import app.l2nx.load.bot.observation.WeightPenaltyShown;
import app.l2nx.load.injection.RunTimeline;
import app.l2nx.load.latency.LatencyRecorder;
import app.l2nx.load.protocol.ClientProtocol;
import app.l2nx.load.protocol.ClientSession;
import app.l2nx.load.protocol.SessionListener;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.LoadScenario;
import app.l2nx.load.scenario.model.ActionSchedule;
import io.netty.channel.EventLoop;
import io.netty.util.concurrent.ScheduledFuture;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * One simulated player. Everything but {@link #start()} and {@link #close()} runs on its session's event loop, so it
 * holds no locks. Latency counts from an intent's intended time (coordinated omission). An intent without a
 * correlation takes the next answer of its kind, so a silently dropped one absorbs that answer and overstates latency.
 */
@Slf4j
public final class LoadBot implements LoadBotView {
    private static final Map<LoadBotState, IntentKind> LIFECYCLE_STEP_INTENTS =
            Collections.unmodifiableMap(new EnumMap<>(Map.of(
                    LoadBotState.LOGIN_AUTH, IntentKind.LOGIN,
                    LoadBotState.SERVER_LIST, IntentKind.SELECT_SERVER,
                    LoadBotState.CHARACTER_SELECT, IntentKind.SELECT_CHARACTER,
                    LoadBotState.ENTERING, IntentKind.ENTER_WORLD)));

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    // What a dead load bot was doing has no answer to come: the death ends these intents, not the server's silence.
    private static final Set<IntentKind> ENDED_BY_DEATH = Collections.unmodifiableSet(EnumSet.of(
            IntentKind.MOVE_TO, IntentKind.SAY, IntentKind.ATTACK, IntentKind.USE_SKILL, IntentKind.USE_ITEM));

    private final LoadBotIdentity identity;
    private final EventLoop loop;
    private final ClientProtocol protocol;
    private final Set<IntentKind> capabilities;
    private final LoadScenario scenario;
    private final LoadBotState finalState;
    private final RunTimeline timeline;
    private final LatencyRecorder latencies;
    private final long intentTimeoutNanos;
    private final long lifecycleTimeoutNanos;
    private final KnownNearest knownNearest;
    private final Runnable onStopped;
    private final SplittableRandom random;
    private final Map<IntentKind, ArrayDeque<Pending>> pending = new EnumMap<>(IntentKind.class);
    private final Int2ObjectOpenHashMap<ObjectSeen> visible = new Int2ObjectOpenHashMap<>();
    private final Collection<ObjectSeen> visibleView = Collections.unmodifiableCollection(visible.values());
    private final Int2ObjectOpenHashMap<DoorSeen> doors = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<PartyMemberShown> party = new Int2ObjectOpenHashMap<>();
    private final Collection<PartyMemberShown> partyView = Collections.unmodifiableCollection(party.values());
    private final long[] failedIntents = new long[IntentKind.values().length];
    private final long[] levelSent;
    private final long[] levelTimeouts;
    private final long[] levelErrors;

    private LoadBotState state = LoadBotState.LOGIN_CONNECT;
    private ClientSession session;
    private LoadBehaviour behaviour;
    private ActionSchedule schedule;
    private long nextIntended;
    private ScheduledFuture<?> nextAction;
    private ScheduledFuture<?> leaveTask;
    private ScheduledFuture<?> expiry;
    private ScheduledFuture<?> lifecycleDeadline;
    private long expiryDeadline;
    private long enteredAt;
    private boolean leaving;
    private boolean overweight;
    private boolean loggedOut;
    private long castEnd;
    private boolean logoutConfirmed;
    private boolean finished;
    private boolean stoppedOnError;
    private boolean reachedFinalState;
    private long reachedFinalStateAt;
    private long stoppedAt;
    private boolean arrivalOver;
    private int selfObjectId;
    private Position position;
    private double runSpeed;
    private int hp;
    private int mp;
    private boolean dead;
    private boolean raiseOffered;
    private int attackTarget;
    private int lastFailedTarget;
    private Union invitation;
    private boolean inClan;

    /**
     * @param knownNearest {@code null} when the run does not ask
     * @param onStopped called once, on the event loop, when the load bot reached {@code STOPPED}
     */
    public LoadBot(
            LoadBotIdentity identity,
            long seed,
            EventLoop loop,
            ClientProtocol protocol,
            LoadScenario scenario,
            RunTimeline timeline,
            LatencyRecorder latencies,
            Duration intentTimeout,
            Duration lifecycleTimeout,
            KnownNearest knownNearest,
            Runnable onStopped) {
        this.identity = identity;
        this.loop = loop;
        this.protocol = protocol;
        capabilities = Set.copyOf(protocol.capabilities());
        this.scenario = scenario;
        finalState = requireFinalState(scenario.finalState());
        this.timeline = timeline;
        this.latencies = latencies;
        intentTimeoutNanos = intentTimeout.toNanos();
        lifecycleTimeoutNanos = lifecycleTimeout.toNanos();
        this.knownNearest = knownNearest;
        this.onStopped = onStopped;
        random = new SplittableRandom(seedOf(seed, identity.index()));
        enteredAt = timeline.startAt(identity.index());
        levelSent = new long[timeline.levels()];
        levelTimeouts = new long[timeline.levels()];
        levelErrors = new long[timeline.levels()];
    }

    /** Intent kinds a load bot sends itself on its way to {@code finalState}; a protocol must express them. */
    public static Set<IntentKind> lifecycleIntents(LoadBotState finalState) {
        requireFinalState(finalState);
        final Set<IntentKind> kinds = EnumSet.noneOf(IntentKind.class);
        for (LoadBotState state : LoadBotState.values()) {
            if (state.compareTo(finalState) >= 0) {
                break;
            }
            final IntentKind kind = LIFECYCLE_STEP_INTENTS.get(state);
            if (kind != null) {
                kinds.add(kind);
            }
        }
        if (finalState == LoadBotState.IN_GAME) {
            kinds.add(IntentKind.LOGOUT);
        }
        return Collections.unmodifiableSet(kinds);
    }

    private static LoadBotState requireFinalState(LoadBotState finalState) {
        if (finalState == null || !finalState.canBeFinal()) {
            throw new IllegalArgumentException("A load scenario's final state must lie after "
                    + LoadBotState.LOGIN_CONNECT + " and up to " + LoadBotState.IN_GAME + ": " + finalState);
        }
        return finalState;
    }

    /** SplitMix64 mix of the run seed and the load bot index. */
    static long seedOf(long seed, int index) {
        long z = seed ^ index * GOLDEN_GAMMA;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Call once; safe from any thread. */
    public void start() {
        loop.execute(() -> {
            schedule(timeline.startAt(identity.index()), this::connect);
            leaveTask = schedule(timeline.leaveAt(identity.index()), this::leave);
        });
    }

    /** Call once the measured window has its place, if it waited for one; safe from any thread. */
    public void leaveAfterTheWindow() {
        loop.execute(() -> {
            if (leaveTask.cancel(false) && !finished) {
                leaveTask = schedule(timeline.leaveAt(identity.index()), this::leave);
            }
        });
    }

    /** Stops the load bot without a logout, from any thread; pending intents of the measured phase count as timeouts. */
    public void close() {
        loop.execute(() -> finish(false));
    }

    /** Whether the load bot stopped on a protocol error or dropped connection; read once its event loop is done. */
    /** Whether the server has shown it a weight penalty: such a character walks slowly or not at all. */
    public boolean overweight() {
        return overweight;
    }

    public boolean stoppedOnError() {
        return stoppedOnError;
    }

    public boolean logoutConfirmed() {
        return logoutConfirmed;
    }

    /** Whether the load bot ever reached its final state; read once its event loop is done. */
    public boolean reachedFinalState() {
        return reachedFinalState;
    }

    public boolean reachedFinalStateBefore(long time) {
        return reachedFinalState && reachedFinalStateAt - time < 0;
    }

    public boolean stoppedOnErrorBefore(long time) {
        return stoppedOnError && stoppedAt - time < 0;
    }

    /** Intents sent with an intended time in the measured window of {@code level}; read once its event loop is done. */
    public long levelSent(int level) {
        return levelSent[level];
    }

    public long levelTimeouts(int level) {
        return levelTimeouts[level];
    }

    public long levelErrors(int level) {
        return levelErrors[level];
    }

    @Override
    public LoadBotIdentity identity() {
        return identity;
    }

    @Override
    public LoadBotState state() {
        return state;
    }

    @Override
    public int selfObjectId() {
        return selfObjectId;
    }

    @Override
    public Position position() {
        return position;
    }

    @Override
    public double runSpeed() {
        return runSpeed;
    }

    @Override
    public int hp() {
        return hp;
    }

    @Override
    public int mp() {
        return mp;
    }

    @Override
    public boolean dead() {
        return dead;
    }

    @Override
    public Union invitation() {
        return invitation;
    }

    @Override
    public boolean inClan() {
        return inClan;
    }

    @Override
    public Collection<PartyMemberShown> party() {
        return partyView;
    }

    @Override
    public boolean raiseOffered() {
        return raiseOffered;
    }

    @Override
    public Collection<ObjectSeen> visibleObjects() {
        return visibleView;
    }

    @Override
    public ObjectSeen visibleObject(int objectId) {
        return visible.get(objectId);
    }

    @Override
    public boolean casting() {
        return timeline.now() < castEnd;
    }

    @Override
    public DoorSeen door(int doorId) {
        return doors.get(doorId);
    }

    @Override
    public long failedIntents(IntentKind kind) {
        return failedIntents[kind.ordinal()];
    }

    @Override
    public int lastFailedTarget() {
        return lastFailedTarget;
    }

    @Override
    public boolean waiting(IntentKind kind) {
        final ArrayDeque<Pending> queue = pending.get(kind);
        return queue != null && !queue.isEmpty() && !queue.peekLast().expired;
    }

    private ScheduledFuture<?> schedule(long intended, Runnable task) {
        return loop.schedule(task, Math.max(0, intended - timeline.now()), TimeUnit.NANOSECONDS);
    }

    private void connect() {
        if (finished) {
            return;
        }
        armLifecycleDeadline();
        try {
            session = protocol.open(identity, loop, new Listener());
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private void leave() {
        leaving = true;
        cancelActions();
        departWhenDrained();
    }

    private void stateChanged(LoadBotState next) {
        // A repeated report of the current state must not resend a lifecycle intent or start a second action chain.
        if (finished || next == state) {
            return;
        }
        left(state, next);
        state = next;
        armLifecycleDeadline();
        if (next != LoadBotState.IN_GAME) {
            cancelActions();
        }
        if (next == LoadBotState.STOPPED) {
            finish(!loggedOut);
            return;
        }
        if (next.inLifecycle() && arrived(next)) {
            return;
        }
        if (departing()) {
            departWhenDrained();
            return;
        }
        switch (next) {
            case LOGIN_AUTH ->
                sendArrival(Login.builder()
                        .account(identity.account())
                        .password(identity.password())
                        .build());
            case SERVER_LIST -> chooseServer();
            case CHARACTER_SELECT -> chooseCharacter();
            case ENTERING -> sendArrival(new EnterWorld());
            case IN_GAME -> enterGame();
            default -> {}
        }
    }

    private void chooseServer() {
        final Duration within = scenario.entersWithin();
        if (within == null) {
            sendArrival(new SelectServer());
            return;
        }
        // The wait is no step of the server: no deadline runs, and the step counts from the choice.
        cancelLifecycleDeadline();
        schedule(timeline.entersAt(identity.index(), within), () -> {
            if (finished || departing() || state != LoadBotState.SERVER_LIST) {
                return;
            }
            enteredAt = timeline.now();
            armLifecycleDeadline();
            sendArrival(new SelectServer());
        });
    }

    private void chooseCharacter() {
        final CreateCharacter character;
        try {
            character = scenario.characterToCreate(identity);
        } catch (RuntimeException e) {
            fail(e);
            return;
        }
        sendArrival(character != null ? character : new SelectCharacter(identity.characterSlot()));
    }

    private void left(LoadBotState left, LoadBotState next) {
        final long now = timeline.now();
        if (left.inLifecycle()
                && next.inLifecycle()
                && left != finalState
                && timeline.countsArrival(identity.index())) {
            latencies.recordStep(left, now - enteredAt);
        }
        enteredAt = now;
    }

    /** Counts from entering the state, so {@code LOGIN_CONNECT} runs from the intended start like its step does. */
    private void armLifecycleDeadline() {
        cancelLifecycleDeadline();
        if (state.compareTo(finalState) < 0) {
            lifecycleDeadline = loop.schedule(
                    this::lifecycleExpired,
                    Math.max(0, enteredAt + lifecycleTimeoutNanos - timeline.now()),
                    TimeUnit.NANOSECONDS);
        }
    }

    private void cancelLifecycleDeadline() {
        if (lifecycleDeadline != null) {
            lifecycleDeadline.cancel(false);
            lifecycleDeadline = null;
        }
    }

    private void lifecycleExpired() {
        lifecycleDeadline = null;
        if (finished) {
            return;
        }
        if (timeline.countsArrival(identity.index())) {
            latencies.recordStepTimeout(state, lifecycleTimeoutNanos);
        } else {
            latencies.recordStepTimeout(state);
        }
        fail(new IllegalStateException(
                "No progress out of " + state + " within " + Duration.ofNanos(lifecycleTimeoutNanos)));
    }

    /** A state past the final one counts as reaching it: an adapter may report several steps at once. */
    private boolean arrived(LoadBotState reached) {
        if (reached.compareTo(finalState) < 0) {
            return false;
        }
        if (!reachedFinalState) {
            reachedFinalState = true;
            reachedFinalStateAt = timeline.now();
        }
        endArrival();
        if (finalState == LoadBotState.IN_GAME) {
            return false;
        }
        finish(false);
        return true;
    }

    private void endArrival() {
        if (!arrivalOver) {
            arrivalOver = true;
            timeline.arrivalOver();
        }
    }

    private void enterGame() {
        try {
            if (behaviour == null) {
                behaviour = scenario.behaviour(this);
                schedule = behaviour.schedule().orElse(null);
            }
        } catch (RuntimeException e) {
            fail(e);
            return;
        }
        // Without a schedule the load bot only waits for its leave task.
        if (schedule == null) {
            return;
        }
        // A fresh phase after every entry: the time spent outside the game is not owed as a burst of actions.
        nextIntended = timeline.now() + schedule.firstDelayNanos(random);
        nextAction = schedule(nextIntended, this::act);
    }

    private void act() {
        nextAction = null;
        final long intended = nextIntended;
        final Intent intent;
        try {
            intent = behaviour.next(this, random);
        } catch (RuntimeException e) {
            fail(e);
            return;
        }
        if (intent instanceof Logout) {
            leave();
            return;
        }
        if (intent != null) {
            send(intent, intended, timeline.countsAction(intended), false);
        }
        if (!finished && !leaving && state == LoadBotState.IN_GAME) {
            nextIntended = intended + schedule.nextDelayNanos(random);
            nextAction = schedule(nextIntended, this::act);
        }
    }

    private void cancelActions() {
        if (nextAction != null) {
            nextAction.cancel(false);
            nextAction = null;
        }
    }

    private void sendArrival(Intent intent) {
        final long now = timeline.now();
        send(intent, now, timeline.countsArrival(identity.index()), true);
    }

    /**
     * @param arrival a lifecycle intent: its failure counts even outside the measured phase, since the load bot it
     *     loses is missing from every later sample
     */
    private void send(Intent intent, long intended, boolean counted, boolean arrival) {
        final IntentKind kind = intent.kind();
        if (!capabilities.contains(kind)) {
            fail(new IllegalStateException("Protocol " + protocol.id() + " cannot express " + kind));
            return;
        }
        if (session == null) {
            fail(new IllegalStateException("Protocol " + protocol.id() + " reported a state before open returned"));
            return;
        }
        if (counted) {
            latencies.recordSent(kind);
        }
        countInLevel(levelSent, intended);
        giveUp(intent);
        if (intent instanceof Attack attack) {
            attackTarget = attack.targetObjectId();
        } else if (intent instanceof AcceptInvitation) {
            invitation = null;
        }
        // Pending before the send: an adapter may acknowledge synchronously inside it.
        pending.computeIfAbsent(kind, k -> new ArrayDeque<>())
                .addLast(new Pending(intended, counted, arrival, intent.correlation(), attackTarget));
        armExpiry(intended + intentTimeoutNanos);
        session.send(intent);
    }

    /** A walk ends what the load bot was about to do to its target, a skill or another target the attack: no answer comes. */
    private void giveUp(Intent next) {
        switch (next) {
            case MoveTo _ -> {
                abandon(IntentKind.ATTACK);
                abandon(IntentKind.USE_SKILL);
            }
            case UseSkill _ -> {
                abandon(IntentKind.ATTACK);
                // One without an answer was refused: the next cast of the same skill must not count as its answer.
                abandon(IntentKind.USE_SKILL);
                replaceWalk();
            }
            case Attack _ -> {
                abandon(IntentKind.ATTACK);
                replaceWalk();
            }
            default -> {}
        }
    }

    /**
     * In the middle of a hit or a cast the server refuses a walk and keeps it for later, and the next order takes its
     * place. A walk it did begin is answered all the same, and that answer still counts, however late.
     */
    private void replaceWalk() {
        final ArrayDeque<Pending> walks = pending.get(IntentKind.MOVE_TO);
        if (walks != null) {
            walks.forEach(walk -> walk.replaced = true);
        }
    }

    private void acknowledged(IntentKind kind) {
        confirmed(kind, takeOldest(kind));
    }

    private void acknowledged(IntentKind kind, Object correlation) {
        confirmed(kind, takeMatching(kind, correlation));
    }

    private void confirmed(IntentKind kind, Pending answered) {
        if (answered == null) {
            return;
        }
        logoutConfirmed |= kind == IntentKind.LOGOUT;
        boolean counted = answered.counted;
        if (timeline.waitsForItsEvent() && scenario.opensWindow(this, kind, answered.target) && timeline.open()) {
            // It is the first of the window, though it was sent before: else a window could begin with a blow and hold
            // none.
            latencies.recordSent(kind);
            counted = true;
        }
        if (!answered.expired) {
            final long latency = timeline.now() - answered.intended;
            if (latency >= intentTimeoutNanos) {
                // The expiry task has not run yet: the intent is late all the same.
                countTimeout(kind, answered);
            } else if (counted) {
                latencies.recordAcknowledged(kind, latency);
            }
        }
        if (kind == IntentKind.CREATE_CHARACTER && !finished && state == LoadBotState.CHARACTER_SELECT) {
            sendArrival(new SelectCharacter(identity.characterSlot()));
        }
        // Between two states no logout can be sent; the character list that follows lets the load bot depart.
        if (kind != IntentKind.LEAVE_WORLD) {
            departWhenDrained();
        }
    }

    private void rejected(IntentKind kind) {
        final Pending head = takeOldest(kind);
        if (head == null) {
            return;
        }
        // An expired intent has already counted as a timeout.
        if (!head.expired) {
            countError(kind, head);
        }
        departWhenDrained();
    }

    private void refused(IntentKind kind) {
        final ArrayDeque<Pending> queue = pending.get(kind);
        if (queue != null && !queue.isEmpty()) {
            queue.peekLast().refused = true;
        }
    }

    private void noteFailure(IntentKind kind, Pending failed) {
        failedIntents[kind.ordinal()]++;
        if ((kind == IntentKind.ATTACK) || (kind == IntentKind.USE_SKILL)) {
            lastFailedTarget = failed.target;
        }
    }

    private void countTimeout(IntentKind kind, Pending waiting) {
        if (waiting.refused && !waiting.replaced) {
            countError(kind, waiting);
            return;
        }
        noteFailure(kind, waiting);
        if (waiting.replaced) {
            countGivenUp(kind, waiting);
            return;
        }
        countInLevel(levelTimeouts, waiting.intended);
        if (waiting.counted) {
            latencies.recordTimeout(kind, intentTimeoutNanos);
        } else if (waiting.arrival) {
            latencies.recordSent(kind);
            latencies.recordTimeout(kind);
        }
    }

    private void countError(IntentKind kind, Pending waiting) {
        noteFailure(kind, waiting);
        countInLevel(levelErrors, waiting.intended);
        if (waiting.counted) {
            latencies.recordError(kind);
        } else if (waiting.arrival) {
            latencies.recordSent(kind);
            latencies.recordError(kind);
        }
    }

    private void countInLevel(long[] counts, long intended) {
        final int level = timeline.levelAt(intended);
        if (level >= 0) {
            counts[level]++;
        }
    }

    /** The oldest pending intent of {@code kind}, expired or not; {@code null} when none is pending. */
    private Pending takeOldest(IntentKind kind) {
        if (finished) {
            return null;
        }
        final ArrayDeque<Pending> queue = pending.get(kind);
        return queue == null ? null : queue.pollFirst();
    }

    private Pending takeMatching(IntentKind kind, Object correlation) {
        if (finished) {
            return null;
        }
        final ArrayDeque<Pending> queue = pending.get(kind);
        if (queue == null) {
            return null;
        }
        for (Iterator<Pending> waiting = queue.iterator(); waiting.hasNext(); ) {
            final Pending candidate = waiting.next();
            if (Objects.equals(candidate.correlation, correlation)) {
                waiting.remove();
                return candidate;
            }
        }
        return null;
    }

    private void armExpiry(long deadline) {
        if (expiry != null) {
            if (deadline - expiryDeadline >= 0) {
                return;
            }
            expiry.cancel(false);
        }
        expiryDeadline = deadline;
        expiry = loop.schedule(this::expire, Math.max(0, deadline - timeline.now()), TimeUnit.NANOSECONDS);
    }

    private void expire() {
        expiry = null;
        if (finished) {
            return;
        }
        final long now = timeline.now();
        final long purgeAge = 2 * intentTimeoutNanos;
        long next = 0;
        boolean any = false;
        for (Map.Entry<IntentKind, ArrayDeque<Pending>> entry : pending.entrySet()) {
            final ArrayDeque<Pending> queue = entry.getValue();
            while (!queue.isEmpty() && queue.peekFirst().expired && now - queue.peekFirst().intended >= purgeAge) {
                queue.pollFirst();
            }
            // Intended times grow along the FIFO, so the expired entries form its head.
            for (Pending waiting : queue) {
                if (waiting.expired) {
                    continue;
                }
                if (now - waiting.intended < intentTimeoutNanos) {
                    final long deadline = waiting.intended + intentTimeoutNanos;
                    if (!any || deadline - next < 0) {
                        next = deadline;
                        any = true;
                    }
                    break;
                }
                waiting.expired = true;
                countTimeout(entry.getKey(), waiting);
            }
            if (!queue.isEmpty() && queue.peekFirst().expired) {
                final long purgeAt = queue.peekFirst().intended + purgeAge;
                if (!any || purgeAt - next < 0) {
                    next = purgeAt;
                    any = true;
                }
            }
        }
        if (any) {
            armExpiry(next);
        }
        departWhenDrained();
    }

    int pendingCount() {
        int count = 0;
        for (ArrayDeque<Pending> queue : pending.values()) {
            count += queue.size();
        }
        return count;
    }

    /**
     * A bot with a final state before the game keeps walking to it past its leave time: leaving would cut short the
     * lifecycle measured.
     */
    private boolean departing() {
        return leaving && finalState == LoadBotState.IN_GAME;
    }

    private void departWhenDrained() {
        if (!departing() || loggedOut || finished) {
            return;
        }
        for (IntentKind kind : pending.keySet()) {
            if (waiting(kind)) {
                return;
            }
        }
        if (state == LoadBotState.IN_GAME) {
            loggedOut = true;
            final long now = timeline.now();
            send(new Logout(), now, timeline.countsAction(now), false);
        } else {
            finish(false);
        }
    }

    private void observed(Observation observation) {
        switch (observation) {
            case Entered entered -> {
                // Back from the character selection: what it saw before is shown again.
                visible.clear();
                party.clear();
                selfObjectId = entered.selfObjectId();
                position = entered.position();
                runSpeed = entered.runSpeed();
            }
            case RunSpeedChanged changed -> runSpeed = changed.runSpeed();
            case WeightPenaltyShown shown -> overweight |= shown.level() > 0;
            case DoorSeen door -> doors.put(door.doorId(), door);
            case Invited invited -> invitation = invited.union();
            case ClanShown _ -> inClan = true;
            case PartyMemberShown member -> party.put(member.objectId(), member);
            case PartyMemberLeft member -> party.remove(member.objectId());
            case PartyClosed _ -> party.clear();
            case ObjectSeen seen -> {
                final ObjectSeen known = visible.get(seen.objectId());
                final boolean stillDead = known != null && known.dead();
                visible.put(
                        seen.objectId(), stillDead ? seen.toBuilder().dead(true).build() : seen);
            }
            case ObjectGone gone -> {
                visible.remove(gone.objectId());
                abandonAttackOn(gone.objectId());
                departWhenDrained();
            }
            case ObjectMoved moved -> {
                if (moved.objectId() == selfObjectId) {
                    position = moved.position();
                } else {
                    visible.computeIfPresent(
                            moved.objectId(),
                            (id, seen) ->
                                    seen.toBuilder().position(moved.position()).build());
                }
            }
            case StatusChanged status -> {
                hp = status.hp();
                mp = status.mp();
            }
            case CastStarted cast -> castEnd = timeline.now() + cast.hitTime().toNanos();
            case Died died -> died(died.objectId());
            case RaiseOffered _ -> raiseOffered = true;
            case Revived revived -> revived(revived.objectId());
        }
    }

    private void died(int objectId) {
        if (objectId == selfObjectId) {
            dead = true;
            ENDED_BY_DEATH.forEach(this::abandon);
        } else {
            markDead(objectId, true);
            abandonAttackOn(objectId);
            if (objectId == attackTarget) {
                abandon(IntentKind.USE_SKILL);
            }
        }
        departWhenDrained();
    }

    private void revived(int objectId) {
        if (objectId == selfObjectId) {
            dead = false;
            raiseOffered = false;
        } else {
            markDead(objectId, false);
        }
    }

    private void markDead(int objectId, boolean value) {
        visible.computeIfPresent(
                objectId, (id, seen) -> seen.toBuilder().dead(value).build());
    }

    private void abandon(IntentKind kind) {
        final ArrayDeque<Pending> queue = pending.get(kind);
        if (queue != null) {
            queue.stream().filter(waiting -> !waiting.expired).forEach(waiting -> countGivenUp(kind, waiting));
            queue.clear();
        }
    }

    /** No timeout, but no answer in time either: the report shows how many there are, or a slow server would hide behind them. */
    private void countGivenUp(IntentKind kind, Pending waiting) {
        if (waiting.counted) {
            latencies.recordGivenUp(kind);
        }
    }

    private void abandonAttackOn(int target) {
        final ArrayDeque<Pending> queue = pending.get(IntentKind.ATTACK);
        if (queue != null) {
            final Object correlation = target;
            queue.removeIf(waiting -> {
                final boolean onTarget = correlation.equals(waiting.correlation);
                if (onTarget && !waiting.expired) {
                    countGivenUp(IntentKind.ATTACK, waiting);
                }
                return onTarget;
            });
        }
    }

    private void frameHandled(long nanos) {
        if (timeline.countsLag(timeline.now())) {
            latencies.recordFrame(nanos);
        }
    }

    /** Part of the arrival, so gated like its steps. */
    private void serverListed(long nanos, boolean counted) {
        if (timeline.countsArrival(identity.index())) {
            // The login server keeps no count for an account without characters: only a load bot that owns one, the
            // one the scenario has nothing to create for, can miss it.
            latencies.recordServerList(nanos, counted || (scenario.characterToCreate(identity) != null));
        }
    }

    private void fail(Throwable cause) {
        if (finished) {
            return;
        }
        log.warn("Load bot {} stopped on an error in state {}", identity.index(), state, cause);
        finish(true);
    }

    private void finish(boolean onError) {
        if (finished) {
            return;
        }
        finished = true;
        state = LoadBotState.STOPPED;
        stoppedOnError = onError;
        stoppedAt = timeline.now();
        if (knownNearest != null) {
            knownNearest.leave(identity.index());
        }
        endArrival();
        cancelActions();
        if (leaveTask != null) {
            leaveTask.cancel(false);
        }
        if (expiry != null) {
            expiry.cancel(false);
            expiry = null;
        }
        cancelLifecycleDeadline();
        for (Map.Entry<IntentKind, ArrayDeque<Pending>> entry : pending.entrySet()) {
            for (Pending waiting : entry.getValue()) {
                if (!waiting.expired) {
                    if (onError) {
                        countError(entry.getKey(), waiting);
                    } else {
                        countTimeout(entry.getKey(), waiting);
                    }
                }
            }
            entry.getValue().clear();
        }
        if (session != null) {
            session.close();
        }
        onStopped.run();
    }

    private final class Listener implements SessionListener {
        @Override
        public void stateChanged(LoadBotState state) {
            LoadBot.this.stateChanged(state);
        }

        @Override
        public void observed(Observation observation) {
            if (!finished) {
                LoadBot.this.observed(observation);
            }
        }

        @Override
        public void acknowledged(IntentKind kind) {
            LoadBot.this.acknowledged(kind);
        }

        @Override
        public void acknowledged(IntentKind kind, Object correlation) {
            LoadBot.this.acknowledged(kind, correlation);
        }

        @Override
        public void rejected(IntentKind kind) {
            LoadBot.this.rejected(kind);
        }

        @Override
        public void refused(IntentKind kind) {
            LoadBot.this.refused(kind);
        }

        @Override
        public void failed(Throwable cause) {
            fail(cause);
        }

        @Override
        public void placeReported(Position place) {
            if (knownNearest != null && !finished) {
                knownNearest.ask(identity.index(), place, visibleView, timeline.now());
            }
        }

        @Override
        public void frameHandled(long nanos) {
            LoadBot.this.frameHandled(nanos);
        }

        @Override
        public void serverListed(long nanos, boolean counted) {
            LoadBot.this.serverListed(nanos, counted);
        }
    }

    /** An intent waiting for its acknowledgement; an expired one only stays to absorb a late acknowledgement. */
    private static final class Pending {
        private final long intended;
        private final boolean counted;
        private final boolean arrival;
        private final Object correlation;
        /** Whom the load bot attacked when it was sent. */
        private final int target;

        private boolean expired;
        private boolean replaced;
        private boolean refused;

        private Pending(long intended, boolean counted, boolean arrival, Object correlation, int target) {
            this.intended = intended;
            this.counted = counted;
            this.arrival = arrival;
            this.correlation = correlation;
            this.target = target;
        }
    }
}
