/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.logging.RateLimitedLog;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * What thousands may do or suffer at the same moment: arrive, be thrown out of a castle, leave the game. A piece of it runs at once while
 * all such work of the interval has taken less than its share, otherwise after what waits already. So one player notices nothing, and
 * the world does not stand still for a crowd.
 */
@Slf4j
public final class MassWork {
    /**
     * Each has a queue of its own. What decides a fight goes first: a blow may not wait until five hundred have gone home. The others
     * keep a quarter of the time while a fight lasts, and take turns: a castle that is emptied does not hold up a traveller.
     */
    public enum Kind {
        /** One player on its own who looks at a screen meanwhile: arrives, goes to a village or back to its characters. */
        PLAYER,
        /** One player whose connection is gone: nobody waits for the end of it. */
        LEAVING,
        /** A character read from the database is built: after a restart everybody comes back at once. */
        LOGIN,
        /**
         * Many at the word of the server: out of a siege, a zone, an instance, and what follows them; the items of an
         * event that ends.
         */
        CROWD,
        /** A PvP flag or karma that others are told of. */
        FLAG,
        /** What a skill does to each of a crowd. */
        HIT,
        /** What a boss leaves. */
        LOOT,
        /** A monster looks for a way around what stands before it. */
        WAY,
        /** What the hour changes: the creatures of day and night, and who feels it. */
        HOUR,
        /** A piece of what a player has ordered to be crafted. */
        CRAFT
    }

    /** Between two portions: up to half of the loop, so that a siege of thousands opens in seconds. */
    static final Duration INTERVAL = Duration.ofMillis(10);

    /** The same while timers are late: a fight elsewhere does not pay for a crowd that moves. */
    static final Duration BUSY_INTERVAL = Duration.ofMillis(25);

    /** Of an interval, for all of it together, and a small part of what the timers of a pass may take. */
    static final Duration SHARE = Duration.ofMillis(5);

    // A kind in neither list would never get its turn.
    static final List<Kind> FIGHT = List.of(Kind.HIT, Kind.FLAG, Kind.WAY);
    /** Whoever looks at a screen has three turns while those who are gone have one. */
    static final List<Kind> OTHERS = List.of(
            Kind.PLAYER,
            Kind.CROWD,
            Kind.LOGIN,
            Kind.PLAYER,
            Kind.LOOT,
            Kind.PLAYER,
            Kind.HOUR,
            Kind.CRAFT,
            Kind.LEAVING);

    /** The others have one part in so many. */
    private static final int OTHERS_PART = 4;

    /** Exits that end together: with more of them the first would wait for the last, and each list is read already. */
    public static final int MOST_TOGETHER = 32;

    private static final int LONG_QUEUE = 100;
    private static final Duration LONG_WAIT = Duration.ofSeconds(1);

    // Not volatile: written in the startup pass of the world loop and read only on that loop.
    private static MassWork installed;

    private final LongSupplier nanoClock;
    private final List<Deque<Piece>> queues = Arrays.stream(Kind.values())
            .<Deque<Piece>>map(_ -> new ArrayDeque<>())
            .toList();
    private final int[] waiting = new int[Kind.values().length];
    private final Turns fight = new Turns(FIGHT);
    private final Turns others = new Turns(OTHERS);
    private long intervalUntil = Long.MIN_VALUE;
    private long spentNanos;
    private long caughtUpAt = Long.MIN_VALUE;
    private final RateLimitedLog rate = RateLimitedLog.everyTenSeconds();
    private boolean running;
    // The kind of the piece that runs now, null between them.
    private Kind runs;
    private boolean wakeUpDue;
    private boolean stopping;

    // By the kind of their exits: who has done its own part and still stands in the lists of the others.
    private final Map<Kind, List<ClientView>> leaving = new EnumMap<>(Kind.class);

    // Of each player its pieces in all queues, or every death in a crowd would search them for its own.
    private final Map<Player, List<Piece>> ofPlayers = new Reference2ObjectOpenHashMap<>();

    /** Done before its turn when its player had to have it first; the queue passes over it then. */
    @RequiredArgsConstructor
    private static final class Piece {
        private final Kind kind;
        // Who gets something by it, null for nobody.
        private final Player of;
        private final Runnable work;
        // The game time it was asked for.
        private final long since;
        private boolean exit;
        private boolean done;
    }

    /** @param nanoClock measures the share */
    public MassWork(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    // Public for the world loop fixture, which lives in another package.
    public static MassWork swap(MassWork next) {
        final MassWork previous = installed;
        installed = next;
        return previous;
    }

    /**
     * Pieces of a kind run in the order they came, so one that has to wait for others comes after them. A failure is logged and never reaches the
     * caller: it would only while there is no crowd.
     */
    public static void run(Kind kind, Runnable piece) {
        WorldPartition.assertOwner();
        installed.add(kind, null, piece);
    }

    /**
     * For work whose caller has to know whether it is done. Within a piece there is always time: it is counted with it.
     *
     * @return {@code false} when it has to wait; it is not in the queue then
     */
    public static boolean runNow(Kind kind, Runnable work) {
        WorldPartition.assertOwner();
        return installed.tryNow(kind, work);
    }

    /**
     * As {@link #run(Kind, Runnable)}, but at once, whatever waits: for work that notes a crowd as it is now and asks for the pieces itself.
     * Its time is taken from theirs, so after a long one they begin later.
     */
    public static void begin(Kind kind, Runnable work) {
        WorldPartition.assertOwner();
        installed.beginNow(kind, work);
    }

    /** As {@link #run(Kind, Runnable)}, but never later than {@link #finish(Player)}. */
    public static void run(Kind kind, Player of, Runnable piece) {
        WorldPartition.assertOwner();
        installed.add(kind, of, piece);
    }

    /**
     * As {@link #run(Kind, Player, Runnable)}, but before all others of the kind: what belongs to the piece that runs now.
     *
     * @param of {@code null} for nobody
     */
    public static void runNext(Kind kind, Player of, Runnable piece) {
        WorldPartition.assertOwner();
        installed.add(new Piece(kind, of, piece, WorldPartition.loop().gameNow()), true);
    }

    /** As {@link #run(Kind, Runnable)} for a whole exit: those that wait behind each other end together. */
    public static void leaveGame(Kind kind, Runnable exit) {
        WorldPartition.assertOwner();
        final Piece piece = new Piece(kind, null, exit, WorldPartition.loop().gameNow());
        piece.exit = true;
        installed.add(piece, false);
    }

    /**
     * The rest of an exit, its player leaves the lists of the others. Each list lies somewhere else in memory, so the exits that wait right
     * behind this one do their own part first, and all of them leave each list at one visit. Nobody is waited for. Outside of a piece the
     * player has left at its own word and looks at a screen.
     */
    public static void leaveLists(ClientView view) {
        WorldPartition.assertOwner();
        installed.join(view, installed.runs == null ? Kind.PLAYER : installed.runs);
    }

    /** For the exits that end now, before all others of their kind: who is waited for at a screen is gone before the next one begins. */
    public static void goOnLeaving(Runnable rest) {
        WorldPartition.assertOwner();
        runNext(installed.runs, null, rest);
    }

    /**
     * Gives the player what is due before something that would cost it: its death, its leaving.
     *
     * @param of {@code null} for nobody
     */
    public static void finish(Player of) {
        WorldPartition.assertOwner();
        final List<Piece> own = of == null ? null : installed.ofPlayers.get(of);
        if (own == null) {
            return;
        }
        // Each is taken out only before it runs: one may kill the player, and that death asks for the rest first.
        for (Piece piece :
                own.stream().sorted(Comparator.comparing(piece -> piece.kind)).toList()) {
            if (!piece.done) {
                installed.leave(piece);
                installed.runOne(piece);
            }
        }
    }

    /** All of it, and whatever comes from now on at once: a server that stops has no timers left. */
    public static void finish() {
        WorldPartition.assertOwner();
        installed.stopping = true;
        installed.runAll();
    }

    /**
     * Moves each player by a piece of {@link Kind#CROWD}. Who is on its way already is left alone: its zones let it go only when it arrives.
     *
     * @param stillDue asked when its turn comes: it may have left the place meanwhile, or the game
     */
    public static void forEach(Iterable<Player> players, Predicate<Player> stillDue, Consumer<Player> piece) {
        WorldPartition.assertOwner();
        for (Player player : players) {
            run(Kind.CROWD, () -> {
                if (player.isOnline() && !player.isTeleporting() && stillDue.test(player)) {
                    piece.accept(player);
                }
            });
        }
    }

    /** So many players wait to arrive that each should leave to others what they can do in turns. */
    public static boolean isLong() {
        WorldPartition.assertOwner();
        return installed.waiting(Kind.PLAYER) >= LONG_QUEUE;
    }

    /** Read for the metrics by another thread: a moment late is no matter. */
    int waiting(Kind kind) {
        return waiting[kind.ordinal()];
    }

    /** Pieces the queues hold, those done before their turn too. */
    int held() {
        return queues.stream().mapToInt(Deque::size).sum();
    }

    private void add(Kind kind, Player of, Runnable work) {
        add(new Piece(kind, of, work, WorldPartition.loop().gameNow()), false);
    }

    private void add(Piece piece, boolean first) {
        final Kind kind = piece.kind;
        if (stopping) {
            enqueue(piece, first);
            runAll();
            return;
        }
        // Those that wait do not run here: the caller may be in the middle of anything.
        if (running || !mayRunAtOnce(kind)) {
            enqueue(piece, first);
            wakeUp();
            return;
        }
        runHere(piece);
    }

    private void beginNow(Kind kind, Runnable work) {
        if (stopping || running) {
            work.run();
            return;
        }
        beginInterval();
        runHere(new Piece(kind, null, work, WorldPartition.loop().gameNow()));
    }

    private void runHere(Piece piece) {
        final Kind kind = piece.kind;
        running = true;
        try {
            runTimed(piece);
            // What it has asked for itself: without a crowd all of it is done when the caller goes on.
            while ((waiting(kind) > 0) && hasTimeFor(kind)) {
                runTimed(take(kind));
            }
        } finally {
            running = false;
            wakeUp();
        }
    }

    private void join(ClientView view, Kind kind) {
        final List<ClientView> together = leaving.computeIfAbsent(kind, _ -> new ArrayList<>());
        together.add(view);
        if (together.size() == 1) {
            addEndOfExits(kind);
        }
    }

    private void addEndOfExits(Kind kind) {
        add(new Piece(kind, null, () -> endExits(kind), WorldPartition.loop().gameNow()), true);
    }

    private void endExits(Kind kind) {
        if (leaving.get(kind).size() < MOST_TOGETHER && letNextExitGoFirst(kind)) {
            return;
        }
        final List<ClientView> together = leaving.remove(kind);
        final int count = Math.min(together.size(), MOST_TOGETHER);
        if (count < together.size()) {
            leaving.put(kind, new ArrayList<>(together.subList(count, together.size())));
            addEndOfExits(kind);
        }
        ClientView.leaveTogether(List.copyOf(together.subList(0, count)));
    }

    /** @return whether one waits right behind; the end of the exits comes after it then */
    private boolean letNextExitGoFirst(Kind kind) {
        final Deque<Piece> queue = queues.get(kind.ordinal());
        final Piece next = queue.peek();
        if (next == null || !next.exit) {
            return false;
        }
        queue.poll();
        addEndOfExits(kind);
        queue.addFirst(next);
        return true;
    }

    private boolean mayRunAtOnce(Kind kind) {
        return (waiting(kind) == 0) && hasTimeFor(kind);
    }

    private boolean hasTimeFor(Kind kind) {
        return (FIGHT.contains(kind) || !fight.isWaiting()) && hasTime();
    }

    private void enqueue(Piece piece, boolean first) {
        final Deque<Piece> queue = queues.get(piece.kind.ordinal());
        if (first) {
            queue.addFirst(piece);
        } else {
            queue.add(piece);
        }
        waiting[piece.kind.ordinal()]++;
        if (piece.of != null) {
            ofPlayers.computeIfAbsent(piece.of, _ -> new ArrayList<>(2)).add(piece);
        }
    }

    /** @return {@code null} when none of the kind waits */
    private Piece take(Kind kind) {
        final Deque<Piece> queue = queues.get(kind.ordinal());
        Piece piece = queue.poll();
        while ((piece != null) && piece.done) {
            piece = queue.poll();
        }
        if (piece != null) {
            leave(piece);
        }
        return piece;
    }

    private void leave(Piece piece) {
        piece.done = true;
        waiting[piece.kind.ordinal()]--;
        if (waiting(piece.kind) == 0) {
            // Only those done before their turn are left, and they would keep their players.
            queues.get(piece.kind.ordinal()).clear();
        }
        final List<Piece> own = ofPlayers.get(piece.of);
        if (own != null) {
            own.remove(piece);
            if (own.isEmpty()) {
                ofPlayers.remove(piece.of);
            }
        }
    }

    // What a piece asks for comes after it, not inside it: a chain of thousands would leave no stack.
    private void runAll() {
        if (running) {
            return;
        }
        running = true;
        try {
            Piece next;
            while ((next = next()) != null) {
                runOne(next);
            }
        } finally {
            running = false;
        }
    }

    private boolean tryNow(Kind kind, Runnable work) {
        if (stopping || running) {
            work.run();
            return true;
        }
        if (!mayRunAtOnce(kind)) {
            return false;
        }
        final long start = nanoClock.getAsLong();
        try {
            work.run();
        } finally {
            spentNanos += nanoClock.getAsLong() - start;
        }
        return true;
    }

    public static final List<List<Long>> ALL_WAITS =
            Arrays.stream(Kind.values()).<List<Long>>map(_ -> new ArrayList<>()).toList();
    public static final long[] NANOS = new long[Kind.values().length];
    public static final long[] TAILS = new long[2];
    public static final List<Long> EACH_TAIL = new ArrayList<>();

    public static void tail(long began) {
        final long took = System.nanoTime() - began;
        TAILS[0]++;
        TAILS[1] += took;
        EACH_TAIL.add(took / 1_000);
    }
    public static boolean exitRuns;
    public static final long[] DONE = new long[Kind.values().length];
    public static final long[] WAITED = new long[Kind.values().length];

    private void runTimed(Piece piece) {
        final long start = nanoClock.getAsLong();
        DONE[piece.kind.ordinal()]++;
        ALL_WAITS.get(piece.kind.ordinal()).add(WorldPartition.loop().gameNow() - piece.since);
        WAITED[piece.kind.ordinal()] = Math.max(WAITED[piece.kind.ordinal()], WorldPartition.loop().gameNow() - piece.since);
        try {
            runOne(piece);
        } finally {
            final long spent = nanoClock.getAsLong() - start;
            spentNanos += spent;
            NANOS[piece.kind.ordinal()] += spent;
        }
    }

    private boolean hasTime() {
        beginInterval();
        return spentNanos < SHARE.toNanos();
    }

    /** Does nothing while one lasts. */
    private void beginInterval() {
        final Loop loop = WorldPartition.loop();
        final long now = loop.gameNow();
        if (now >= intervalUntil) {
            intervalUntil = now + (loop.isBehind() ? BUSY_INTERVAL : INTERVAL).toMillis();
            spentNanos = 0;
        }
    }

    private void runWaiting() {
        wakeUpDue = false;
        running = true;
        try {
            while (anyWaits() && hasTime()) {
                final boolean bothWait = fight.isWaiting() && others.isWaiting();
                final Turns turns = whoseTurn();
                final Piece piece = turns.next();
                warnOfLongWait(piece);
                final long before = spentNanos;
                runTimed(piece);
                if (bothWait) {
                    turns.nanos += spentNanos - before;
                } else {
                    fight.nanos = 0;
                    others.nanos = 0;
                }
            }
        } finally {
            running = false;
            wakeUp();
        }
    }

    private void warnOfLongWait(Piece piece) {
        final Loop loop = WorldPartition.loop();
        if (loop.isCatchingUp()) {
            // Everything waits after a start, and nobody is let in yet.
            caughtUpAt = loop.gameNow();
            return;
        }
        final long waited = loop.gameNow() - Math.max(piece.since, caughtUpAt);
        if ((waited > LONG_WAIT.toMillis()) && rate.tryAcquire(piece.kind.name())) {
            log.warn("Mass work {} has waited for {} ms, {} more wait", piece.kind, waited, waiting(piece.kind));
        }
    }

    private boolean anyWaits() {
        for (int count : waiting) {
            if (count > 0) {
                return true;
            }
        }
        return false;
    }

    /** @return {@code null} when nothing waits */
    private Piece next() {
        return whoseTurn().next();
    }

    private Turns whoseTurn() {
        if (!fight.isWaiting()) {
            return others;
        }
        return others.isWaiting() && (others.nanos * (OTHERS_PART - 1) < fight.nanos) ? others : fight;
    }

    @RequiredArgsConstructor
    private final class Turns {
        private final List<Kind> kinds;
        private int turn;
        // Spent while both of them wait: what it took in quiet times is not held against it.
        private long nanos;

        // Asked before each piece, so without a stream.
        private boolean isWaiting() {
            for (int i = 0; i < kinds.size(); i++) {
                if (waiting(kinds.get(i)) > 0) {
                    return true;
                }
            }
            return false;
        }

        /** @return the first of the kind whose turn it is, {@code null} when none of them waits */
        private Piece next() {
            for (int i = 0; i < kinds.size(); i++) {
                final Piece piece = take(kinds.get(turn));
                turn = (turn + 1) % kinds.size();
                if (piece != null) {
                    return piece;
                }
            }
            return null;
        }
    }

    private void runOne(Piece piece) {
        final Kind before = runs;
        runs = piece.kind;
        try {
            piece.work.run();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("A piece of mass work failed", e);
        } finally {
            runs = before;
        }
    }

    private void wakeUp() {
        if (stopping) {
            // The stop has come from within a piece.
            runAll();
            return;
        }
        if (wakeUpDue || !anyWaits()) {
            return;
        }
        wakeUpDue = true;
        final Loop loop = WorldPartition.loop();
        final long delay = hasTime() ? 0 : intervalUntil - loop.gameNow();
        loop.schedule(this::runWaiting, delay, TimeUnit.MILLISECONDS);
    }
}
