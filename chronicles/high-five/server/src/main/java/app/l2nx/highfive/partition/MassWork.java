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
import java.util.function.LongSupplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * What thousands may do or suffer at the same moment: arrive, be thrown out of a castle, leave the game. One player notices nothing of it,
 * and the world does not stand still for a crowd:
 *
 * <ul>
 *   <li>All of it together has a share of each interval. A piece runs at once while there is time and none of its kind waits.
 *   <li>Those that wait have a quarter of the share in any case, whatever runs at once beside them, and keep their order within a kind.
 *   <li>Of those that wait, what decides a fight goes first. The others have a quarter of the time meanwhile, and take turns.
 *   <li>{@link #begin} is for what cannot wait. It is counted like a piece, and nothing that waited before runs within it.
 * </ul>
 */
@Slf4j
public final class MassWork {
    /** Each has a queue of its own: a blow may not wait until five hundred have gone home, nor a traveller for a castle that is emptied. */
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

    /** One part in so many: of a share for those that wait, and of their time for the others beside a fight. */
    private static final int QUARTER = 4;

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
    private final class Piece implements Runnable {
        private final Kind kind;
        // Who gets something by it, null for nobody.
        private final Player of;
        private final Runnable work;
        private final long since = WorldPartition.loop().gameNow();
        // A whole one, from its first step on.
        private boolean exit;
        private boolean done;

        @Override
        public void run() {
            final Kind before = runs;
            runs = kind;
            try {
                work.run();
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                log.error("A piece of mass work failed", e);
            } finally {
                runs = before;
            }
        }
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
        installed.add(kind, null, piece, false);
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
     * At once, whatever waits: for work that notes a crowd as it is now and asks for the pieces itself. Its time is taken from theirs, so
     * after a long one they begin later. Unlike a piece it fails before its caller.
     */
    public static void begin(Kind kind, Runnable work) {
        WorldPartition.assertOwner();
        installed.beginNow(kind, work);
    }

    /** As {@link #run(Kind, Runnable)}, but never later than {@link #finish(Player)}. */
    public static void run(Kind kind, Player of, Runnable piece) {
        WorldPartition.assertOwner();
        installed.add(kind, of, piece, false);
    }

    /**
     * As {@link #run(Kind, Player, Runnable)}, but before all others of the kind: what belongs to the piece that runs now.
     *
     * @param of {@code null} for nobody
     */
    public static void runNext(Kind kind, Player of, Runnable piece) {
        WorldPartition.assertOwner();
        installed.add(kind, of, piece, true);
    }

    /** As {@link #run(Kind, Runnable)} for a whole exit: those that wait behind each other end together. */
    public static void leaveGame(Kind kind, Runnable exit) {
        WorldPartition.assertOwner();
        installed.addExit(kind, exit);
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
                piece.run();
            }
        }
    }

    /** All of it, and whatever comes from now on at once: a server that stops has no timers left. */
    public static void finish() {
        WorldPartition.assertOwner();
        installed.stopping = true;
        installed.runAll();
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

    private void add(Kind kind, Player of, Runnable work, boolean first) {
        add(new Piece(kind, of, work), first);
    }

    private void addExit(Kind kind, Runnable exit) {
        final Piece piece = new Piece(kind, null, exit);
        piece.exit = true;
        add(piece, false);
    }

    private void add(Piece piece, boolean first) {
        final Kind kind = piece.kind;
        if (stopping) {
            enqueue(piece, first);
            runAll();
            return;
        }
        // Those that wait do not run here: the caller may be in the middle of anything.
        if (running) {
            // Whatever runs now looks for those that wait when it ends, and only then is its time known.
            enqueue(piece, first);
            return;
        }
        if (!mayRunAtOnce(kind)) {
            enqueue(piece, first);
            wakeUp();
            return;
        }
        beginNow(kind, piece);
    }

    private void beginNow(Kind kind, Runnable work) {
        if (stopping || running) {
            work.run();
            return;
        }
        final boolean othersWait = waiting(kind) > 0;
        running = true;
        try {
            runTimed(work);
            // What it has asked for itself: without a crowd all of it is done when the caller goes on.
            while (!othersWait && (waiting(kind) > 0) && hasTimeFor(kind)) {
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
        add(kind, null, () -> endExits(kind), true);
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
                next.run();
            }
        } finally {
            running = false;
        }
    }

    private boolean tryNow(Kind kind, Runnable work) {
        if (!stopping && !running && !mayRunAtOnce(kind)) {
            return false;
        }
        beginNow(kind, work);
        return true;
    }

    public static final List<List<Long>> ALL_WAITS =
            Arrays.stream(Kind.values()).<List<Long>>map(_ -> new ArrayList<>()).toList();
    public static final long[] NANOS = new long[Kind.values().length];
    public static final long[] TAILS = new long[2];
    public static final List<Long> EACH_TAIL = new ArrayList<>();
    public static boolean exitRuns;
    public static final long[] DONE = new long[Kind.values().length];
    public static final long[] WAITED = new long[Kind.values().length];

    public static void tail(long began) {
        final long took = System.nanoTime() - began;
        TAILS[0]++;
        TAILS[1] += took;
        EACH_TAIL.add(took / 1_000);
    }

    private void runTimed(Runnable work) {
        if (work instanceof Piece piece) {
            final int kind = piece.kind.ordinal();
            DONE[kind]++;
            final long waited = WorldPartition.loop().gameNow() - piece.since;
            ALL_WAITS.get(kind).add(waited);
            WAITED[kind] = Math.max(WAITED[kind], waited);
        }
        beginInterval();
        final long start = nanoClock.getAsLong();
        try {
            work.run();
        } finally {
            spentNanos += nanoClock.getAsLong() - start;
            if (work instanceof Piece piece) {
                NANOS[piece.kind.ordinal()] += nanoClock.getAsLong() - start;
            }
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
            long ofThoseWhoWaited = 0;
            while (anyWaits() && (hasTime() || (ofThoseWhoWaited < SHARE.toNanos() / QUARTER))) {
                final boolean bothWait = fight.isWaiting() && others.isWaiting();
                final Turns turns = whoseTurn();
                final Piece piece = turns.next();
                warnOfLongWait(piece);
                final long before = spentNanos;
                runTimed(piece);
                final long spent = spentNanos - before;
                ofThoseWhoWaited += spent;
                if (bothWait) {
                    turns.nanos += spent;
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
        return others.isWaiting() && (others.nanos * (QUARTER - 1) < fight.nanos) ? others : fight;
    }

    @RequiredArgsConstructor
    private final class Turns {
        private final List<Kind> kinds;
        private int turn;
        // Spent in its turns while both of them wait. Not what ran at once: that would add up to a debt without end.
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
