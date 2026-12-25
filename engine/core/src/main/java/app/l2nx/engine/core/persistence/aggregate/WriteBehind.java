/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimerQueue;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Meter.MeterProvider;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.backoff.BackOffExecution;

/**
 * Saves the registered aggregates on their windows, staggered by id so saves spread instead of one global flush. Owning
 * loop only: the diff runs here, the write on the task executor.
 *
 * <p>A move between holders links the aggregates and unheld rows it touched and saves them in one synchronous-commit
 * transaction: saved apart, a crash between the saves would keep one end of the move. None is saved alone until it
 * commits.
 */
@Slf4j
public final class WriteBehind implements AggregateHolds {
    public static final String DIFF = "l2nx.persistence.diff";
    public static final String UNSAVED_AGE = "l2nx.persistence.unsaved.age";
    public static final String LINKED_MEMBERS = "l2nx.persistence.linked.members";
    public static final String REPEATED_TAG = "repeated";
    /** The buckets of the histogram end here; more members count all the same. */
    private static final double MOST_EXPECTED_MEMBERS = 10_000;

    private static final long BUSY_RETRY_MILLIS = 1_000;

    static final int MANY_UNHELD_ROWS = 1_000;

    /** So often on average the members of a group are taken before it stops to wait for the moves among them to end. */
    private static final int MOST_TAKES = 4;

    private static final Duration QUESTION_PAUSE = Duration.ofSeconds(5);

    private final AggregateWriter writer;
    private final InFlightAggregates inFlight;
    private final Loop loop;
    private final long intervalMillis;
    private final LoopShare share;
    private final HandBack handBack;
    private final MeterProvider<Timer> diffs;
    private final MeterProvider<DistributionSummary> linkedMembers;
    private final Map<UUID, Registration> registered = new HashMap<>();
    // Value: dirty since. Insertion order keeps the oldest first.
    private final LinkedHashMap<Registration, Long> dirty = new LinkedHashMap<>();
    private final Map<UUID, LinkedGroup> linked = new HashMap<>();
    private final Map<UnheldRow, LinkedGroup> linkedRows = new HashMap<>();
    // A row written again waits for the group writing it now, whose commit hands the row its version.
    private final Map<UnheldRow, LinkedGroup> writingRows = new HashMap<>();
    private final Set<LinkedGroup> groups = new LinkedHashSet<>();
    // The groups this pass linked: they start once the pass has run its work, so each holds its whole move.
    private final Set<LinkedGroup> linking = new LinkedHashSet<>();
    private Move move;
    private boolean lastSaves;
    private boolean noNewGroups;
    // Of the last saves: who is not committed yet, with the failure of the last try, null before one.
    private final Map<UUID, Throwable> uncommitted = new LinkedHashMap<>();
    private Throwable lastFailure;
    private long commits;
    private boolean windowsEnded;
    private boolean asking;

    /**
     * @param interval the window of each aggregate
     * @param linkedShare see {@link PersistenceProperties}
     */
    public WriteBehind(
            AggregateWriter writer,
            InFlightAggregates inFlight,
            Loop loop,
            Duration interval,
            Duration linkedShare,
            MeterRegistry registry) {
        this(writer, inFlight, loop, interval, linkedShare, System::nanoTime, registry);
    }

    /** @param nanoClock measures the share */
    WriteBehind(
            AggregateWriter writer,
            InFlightAggregates inFlight,
            Loop loop,
            Duration interval,
            Duration linkedShare,
            LongSupplier nanoClock,
            MeterRegistry registry) {
        this.writer = writer;
        this.inFlight = inFlight;
        this.loop = loop;
        this.intervalMillis = interval.toMillis();
        this.share = new LoopShare(loop, linkedShare, nanoClock);
        this.handBack = new HandBack(loop, share, this::committedLinked);
        this.diffs = Timer.builder(DIFF)
                .description("What the loop does for the diff of an aggregate: the snapshots and the small parts")
                .withRegistry(registry);
        this.linkedMembers = DistributionSummary.builder(LINKED_MEMBERS)
                .description("Aggregates of one linked save")
                .publishPercentileHistogram()
                .minimumExpectedValue(1.0)
                .maximumExpectedValue(MOST_EXPECTED_MEMBERS)
                .withRegistry(registry);
    }

    /** The first window ends at an offset of the id, so aggregates registered together do not save together. */
    public void register(Aggregate aggregate) {
        unregister(aggregate.id());
        final long offset = Math.floorMod(aggregate.id().getLeastSignificantBits(), intervalMillis);
        final Registration registration = new Registration(aggregate, loop.gameNow() + offset);
        registered.put(aggregate.id(), registration);
        arm(registration, registration.due);
    }

    public void unregister(UUID aggregateId) {
        final Registration registration = registered.remove(aggregateId);
        if (registration != null) {
            registration.timer.cancel(false);
            dirty.remove(registration);
        }
    }

    public Optional<Aggregate> find(UUID aggregateId) {
        return Optional.ofNullable(registered.get(aggregateId)).map(Registration::aggregate);
    }

    /** A copy: work on one of them may unregister it. */
    public List<Aggregate> aggregates() {
        return registered.values().stream().map(Registration::aggregate).toList();
    }

    /** Whether memory differs from the committed rows: a commit covers only the diff its save took, so ask after it. */
    public boolean hasUnsavedChanges(UUID aggregateId) {
        final Aggregate aggregate = find(aggregateId)
                .orElseThrow(() -> new IllegalStateException("Aggregate " + aggregateId + " is not registered"));
        return aggregate.parts().stream().anyMatch(part -> !part.changes().isEmpty());
    }

    private void arm(Registration registration, long deadline) {
        registration.timer =
                loop.schedule(() -> windowEnded(registration), deadline - loop.gameNow(), TimeUnit.MILLISECONDS);
    }

    private void windowEnded(Registration registration) {
        if (windowsEnded) {
            return;
        }
        final UUID aggregateId = registration.aggregate.id();
        final long now = loop.gameNow();
        if (writer.isDatabaseAway()) {
            // Everybody keeps the own window, so they are not all saved in the pass that knows of its return.
            registration.due = TimerQueue.nextFixedRateDeadline(registration.due, intervalMillis, now);
            arm(registration, registration.due);
            return;
        }
        final LinkedGroup group = linked.get(aggregateId);
        if ((group == null) && !inFlight.tryBegin(aggregateId)) {
            arm(registration, now + BUSY_RETRY_MILLIS);
            return;
        }
        registration.due = TimerQueue.nextFixedRateDeadline(registration.due, intervalMillis, now);
        arm(registration, registration.due);
        if (group != null) {
            request(group);
        } else {
            start(registration.aggregate, CommitMode.PERIODIC, outcome -> {});
        }
    }

    /**
     * Inside {@link #move} the aggregates and unheld rows join that move, otherwise this call is the move. Its group
     * merges with every group not yet writing that shares one of them; unregistered ids are dropped at start. What that
     * group has taken of them is from before the move, and may be half of it: it takes them again.
     */
    public void link(Collection<UUID> aggregateIds, Collection<UnheldRow> unheld) {
        if (move != null) {
            move.members.addAll(aggregateIds);
            unheld.forEach(row -> replace(move.unheld, row));
            return;
        }
        if (linking.isEmpty()) {
            loop.defer(this::startLinking);
        }
        final LinkedGroup group = new LinkedGroup(loop.gameNow());
        groups.add(group);
        linking.add(group);
        final LinkedGroup joined = gather(group, aggregateIds, unheld);
        unheld.forEach(row -> replace(joined.unheld, row));
        joined.taken.keySet().removeAll(aggregateIds);
    }

    /**
     * The only way into a group: whoever another group holds brings all of it along, so no aggregate or row is ever in
     * two of them. A row another group holds keeps its instance there.
     *
     * @return the group that holds them all
     */
    private LinkedGroup gather(LinkedGroup group, Collection<UUID> aggregateIds, Collection<UnheldRow> unheld) {
        LinkedGroup gathered = group;
        for (UUID aggregateId : aggregateIds) {
            final LinkedGroup other = linked.get(aggregateId);
            if (other == null) {
                gathered.members.add(aggregateId);
                linked.put(aggregateId, gathered);
            } else if (other != gathered) {
                gathered = merge(other, gathered);
            }
        }
        for (UnheldRow row : unheld) {
            final LinkedGroup other = linkedRows.get(row);
            if (other == null) {
                gathered.unheld.add(row);
                linkedRows.put(row, gathered);
            } else if (other != gathered) {
                gathered = merge(other, gathered);
            }
        }
        return gathered;
    }

    private static void replace(Set<UnheldRow> rows, UnheldRow row) {
        rows.remove(row);
        rows.add(row);
    }

    /**
     * What the work links, and every unheld row written meanwhile, commit together; a move touching one holder and no
     * unheld row links nothing. A nested move is part of the outer one.
     */
    public <T> T move(Supplier<T> work) {
        if (move != null) {
            return work.get();
        }
        final Move current = new Move();
        move = current;
        try {
            return work.get();
        } finally {
            move = null;
            if (!current.unheld.isEmpty() || (current.members.size() > 1)) {
                link(current.members, current.unheld);
            }
        }
    }

    public void move(Runnable work) {
        move(() -> {
            work.run();
            return null;
        });
    }

    public boolean isMoving() {
        return move != null;
    }

    /**
     * Inside a move the aggregate commits with the rest of it, as a state the move pays or buys (a treasury, a clan's
     * reputation); outside one its own window saves it.
     */
    public void join(UUID aggregateId) {
        if (move != null) {
            move.members.add(aggregateId);
        }
    }

    /**
     * Hands the write of a row no aggregate holds, with the holders it left, to the running move or to the uncommitted
     * group writing it: written apart, it could commit without the rest of its move or race that group.
     *
     * @return {@code false} when there is neither: the caller writes the row itself
     */
    public boolean linkUnheld(Collection<UUID> previousHolders, UnheldRow row) {
        if ((move == null) && !awaitsWrite(row)) {
            return false;
        }
        link(previousHolders, List.of(row));
        return true;
    }

    /** Whether a write of the row is linked or running: the row may then exist though its owner does not know yet. */
    public boolean awaitsWrite(UnheldRow row) {
        return linkedRows.containsKey(row) || writingRows.containsKey(row);
    }

    /**
     * Whether so many unheld rows wait for a commit that work on thousands of them, which can wait, hands over no more for now. The rows
     * of the aggregates need no such question: there are never more of those than aggregates.
     */
    public boolean isBehind() {
        return linkedRows.size() + writingRows.size() >= MANY_UNHELD_ROWS;
    }

    /** Whether the aggregate waits in a group not yet writing: a value transaction now would commit part of a move. */
    public boolean isLinked(UUID aggregateId) {
        return linked.containsKey(aggregateId);
    }

    // A linked aggregate is refused: the value transaction would commit its end of a move without the other one.
    @Override
    public void hold(Set<UUID> aggregateIds, Runnable held, Runnable refused) {
        if (writer.isDatabaseAway() || aggregateIds.stream().anyMatch(id -> isLinked(id) || inFlight.isInFlight(id))) {
            refused.run();
            return;
        }
        aggregateIds.forEach(inFlight::tryBegin);
        final boolean repeated = isAnyToReconcile(aggregateIds);
        final List<LinkedMember> members;
        try {
            members = aggregateIds.stream()
                    .map(registered::get)
                    .filter(Objects::nonNull)
                    .map(registration -> take(registration, repeated))
                    .toList();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Rows of {} not taken before a value transaction", aggregateIds, e);
            end(aggregateIds);
            refused.run();
            return;
        }
        if (members.stream().allMatch(LinkedMember::isEmpty)) {
            held.run();
            return;
        }
        markDirty(members);
        writer.writeLinked(
                members.stream().map(LinkedMember::toWrite).toList(),
                Map.of(),
                repeated,
                loop::execute,
                written -> handBack.start(members, written, outcome -> {
                    if (outcome instanceof SaveOutcome.Committed) {
                        held.run();
                        return;
                    }
                    askIfAway(outcome);
                    aggregateIds.forEach(id -> notCommitted(id, outcome));
                    end(aggregateIds);
                    refused.run();
                }));
    }

    @Override
    public void end(Set<UUID> aggregateIds) {
        aggregateIds.forEach(inFlight::end);
    }

    /** A linked aggregate joins its group: its outcome is the group's. While its rows are taken or written it is saved after that. */
    public void save(UUID aggregateId, CommitMode mode, Consumer<SaveOutcome> onOutcome) {
        final Aggregate aggregate = find(aggregateId)
                .orElseThrow(() -> new IllegalStateException("Aggregate " + aggregateId + " is not registered"));
        save(aggregate, mode, onOutcome);
    }

    /**
     * The last saves of a stopping server. A failed one is retried on a loop timer until {@link #endLastSaves}: lost
     * progress is worse than a long stop. Moves that timers make meanwhile are waited for too: the caller takes the aggregates apart
     * next, and a move written after that would lose one of its ends.
     */
    public void saveAll(Runnable whenAllCommitted) {
        beginLastSaves();
        final List<Aggregate> aggregates = aggregates();
        final Runnable committed = onLastOf(aggregates.size() + groups.size(), () -> commitMoves(whenAllCommitted));
        if (aggregates.isEmpty() && groups.isEmpty()) {
            whenAllCommitted.run();
            return;
        }
        final List<LinkedGroup> waiting = List.copyOf(groups);
        // The save of a window may have failed at its commit just before: then nobody knows whether the rows are there.
        aggregates.forEach(aggregate -> uncommitted.put(aggregate.id(), registered.get(aggregate.id()).failure));
        aggregates.forEach(aggregate -> saveUntilCommitted(aggregate, ScheduledRetry.pauses(), committed));
        waiting.forEach(group -> untilCommitted(group, committed));
    }

    private void beginLastSaves() {
        lastSaves = true;
        handBack.finish();
    }

    /** How many of the last saves have not committed yet. */
    public int lastSavesLeft() {
        return uncommitted.size() + groups.size();
    }

    /** Saves the database has taken: while it grows, waiting for the others is worth it. */
    public long commits() {
        return commits;
    }

    /** A stop has begun and will save everybody: no window starts a save any more, or there would always be one running. */
    public void endWindows() {
        windowsEnded = true;
    }

    /** Of the last saves; {@code null} when none has failed yet. */
    public Throwable lastFailure() {
        return lastFailure;
    }

    /**
     * The stop waits no longer: no save and no waiting group starts any more, so no move is written by one end only. A save
     * that is in the database at this moment goes on.
     */
    public void endLastSaves() {
        noNewGroups = true;
        writer.close();
    }

    /** Whose rows the database is writing now. */
    public Set<UUID> inDatabase() {
        return writer.inDatabase();
    }

    /**
     * What memory holds and no commit has confirmed, for the log of a stop that gives up. Once the last saves have begun, only
     * those of them that have not committed: the rows of whoever is in the game change again with the time.
     */
    public List<Unsaved> unsaved() {
        final List<Unsaved> unsaved = new ArrayList<>();
        for (Registration registration : registered.values()) {
            final Aggregate aggregate = registration.aggregate;
            if (lastSaves && !uncommitted.containsKey(aggregate.id()) && !linked.containsKey(aggregate.id())) {
                continue;
            }
            final String rows = Unsaved.rowsOf(aggregate);
            if (!rows.isEmpty()) {
                unsaved.add(Unsaved.builder()
                        .type(aggregate.type())
                        .id(aggregate.id())
                        .rows(rows)
                        .failure(uncommitted.get(aggregate.id()))
                        .build());
            }
        }
        for (LinkedGroup group : groups) {
            for (UnheldRow row : group.unheld) {
                unsaved.add(Unsaved.builder()
                        .type("no holder")
                        .id(row.id())
                        .rows(row.toString())
                        .failure(lastFailure)
                        .build());
            }
        }
        return unsaved;
    }

    // Only a save that was tried finds out, and its outcome comes by here.
    private void askIfAway(SaveOutcome outcome) {
        if (outcome instanceof SaveOutcome.Failed && !asking && writer.isDatabaseAway()) {
            asking = true;
            ask();
        }
    }

    private void ask() {
        writer.askForTheDatabase(loop::execute, () -> {
            if (writer.isDatabaseAway()) {
                loop.schedule(this::ask, QUESTION_PAUSE.toMillis(), TimeUnit.MILLISECONDS);
            } else {
                asking = false;
            }
        });
    }

    /** One that was not tried has hidden no commit. */
    private static boolean wasTried(SaveOutcome outcome) {
        return !(outcome instanceof SaveOutcome.Failed failed) || failed.tried();
    }

    private void noteFailure(SaveOutcome outcome) {
        if ((outcome instanceof SaveOutcome.Failed(Throwable cause))
                && !(cause instanceof AggregateWriter.WriterClosedException)) {
            lastFailure = cause;
        }
    }

    /**
     * The last saves of a loop that died: what can start starts now, once. A group that still waits for another write
     * never starts: the caller takes the aggregates apart next, and it would write what is left of a move.
     */
    public void startLastSaves() {
        beginLastSaves();
        startLinking();
        saveAll(() -> {});
        noNewGroups = true;
    }

    private void commitMoves(Runnable whenAllCommitted) {
        if (groups.isEmpty()) {
            whenAllCommitted.run();
            return;
        }
        final Runnable committed = onLastOf(groups.size(), () -> commitMoves(whenAllCommitted));
        List.copyOf(groups).forEach(group -> untilCommitted(group, committed));
    }

    private static Runnable onLastOf(int count, Runnable work) {
        final int[] left = {count};
        return () -> {
            left[0]--;
            if (left[0] == 0) {
                work.run();
            }
        };
    }

    /** Work that would go on making moves stops here, or {@link #saveAll} might never end. */
    public boolean isLastSaves() {
        return lastSaves;
    }

    public Duration unsavedAge() {
        final long now = loop.gameNow();
        long oldest = dirty.isEmpty() ? now : dirty.firstEntry().getValue();
        for (LinkedGroup group : groups) {
            oldest = Math.min(oldest, group.linkedAt);
        }
        return Duration.ofMillis(now - oldest);
    }

    // A failed group retries on its own pauses and may merge into another meanwhile: the wait follows it.
    private void untilCommitted(LinkedGroup group, Runnable committed) {
        final LinkedGroup target = group.resolve();
        // One with nothing to write ends at once, so the one before it may have let it end already: nobody would answer
        // any more.
        if (target.committed) {
            committed.run();
            return;
        }
        target.waiters.add(outcome -> {
            noteFailure(outcome);
            if (outcome instanceof SaveOutcome.Committed) {
                committed.run();
            } else if (!noNewGroups) {
                untilCommitted(target, committed);
            }
        });
        request(target);
    }

    private void saveUntilCommitted(Aggregate aggregate, BackOffExecution pauses, Runnable committed) {
        save(aggregate, CommitMode.SYNCHRONOUS, outcome -> {
            noteFailure(outcome);
            if (outcome instanceof SaveOutcome.Committed) {
                uncommitted.remove(aggregate.id());
                committed.run();
                return;
            }
            if (wasTried(outcome)) {
                uncommitted.put(aggregate.id(), lastFailure);
            } else {
                // One that was tried before may have committed.
                uncommitted.putIfAbsent(aggregate.id(), lastFailure);
            }
            if (!noNewGroups) {
                loop.schedule(
                        () -> saveUntilCommitted(aggregate, pauses, committed),
                        pauses.nextBackOff(),
                        TimeUnit.MILLISECONDS);
            }
        });
    }

    /** An aggregate unregistered while its save waited may be torn down: its diff would delete rows a load reads. */
    private void save(Aggregate aggregate, CommitMode mode, Consumer<SaveOutcome> onOutcome) {
        inFlight.whenIdle(aggregate.id(), () -> {
            if (find(aggregate.id())
                    .filter(registeredNow -> registeredNow == aggregate)
                    .isEmpty()) {
                onOutcome.accept(new SaveOutcome.Committed());
                return;
            }
            final LinkedGroup group = linked.get(aggregate.id());
            if (group != null) {
                group.waiters.add(onOutcome);
                request(group);
                return;
            }
            if (writer.isDatabaseAway()) {
                onOutcome.accept(new SaveOutcome.Failed(writer.databaseAway()));
                return;
            }
            inFlight.tryBegin(aggregate.id());
            start(aggregate, mode, onOutcome);
        });
    }

    private void startLinking() {
        final List<LinkedGroup> started = List.copyOf(linking);
        linking.clear();
        started.forEach(this::request);
    }

    /**
     * The smaller one into the other. Both are groups that {@link #linked} and {@link #linkedRows} name for all they hold.
     */
    private LinkedGroup merge(LinkedGroup one, LinkedGroup other) {
        final boolean isOneBigger = one.members.size() >= other.members.size();
        final LinkedGroup into = isOneBigger ? one : other;
        final LinkedGroup from = isOneBigger ? other : one;
        into.members.addAll(from.members);
        from.members.forEach(member -> linked.put(member, into));
        into.unheld.addAll(from.unheld);
        from.unheld.forEach(row -> linkedRows.put(row, into));
        into.waiters.addAll(from.waiters);
        into.held.addAll(from.held);
        into.taken.putAll(from.taken);
        into.takes += from.takes;
        into.reconcile |= from.reconcile;
        into.requested |= from.requested;
        into.linkedAt = Math.min(into.linkedAt, from.linkedAt);
        // The later retry wins with the pauses that led to it, so a failed group never retries early by merging.
        if (from.notBefore > into.notBefore) {
            into.notBefore = from.notBefore;
            into.pauses = from.pauses;
        }
        from.mergedInto = into;
        groups.remove(from);
        if (linking.remove(from)) {
            linking.add(into);
        }
        return into;
    }

    private void request(LinkedGroup group) {
        final LinkedGroup target = group.resolve();
        if (target.committed) {
            return;
        }
        target.requested = true;
        tryStart(target);
    }

    private void tryStart(LinkedGroup group) {
        if (noNewGroups || group.writing || group.waiting || !group.requested || linking.contains(group)) {
            return;
        }
        // Its next portion comes with the timer: asked by every window and every move, it would take more than its
        // share.
        if (group.timer && !lastSaves) {
            return;
        }
        final long now = loop.gameNow();
        if (now < group.notBefore) {
            requestIn(group, group.notBefore - now);
            return;
        }
        // Often a single connection was lost and the database is back at once: somebody may wait for this save to come
        // in again.
        if (writer.isDatabaseAway()) {
            requestIn(group, BUSY_RETRY_MILLIS);
            return;
        }
        for (UUID member : group.members) {
            if (!group.held.contains(member) && inFlight.isInFlight(member)) {
                group.waiting = true;
                inFlight.whenIdle(member, () -> {
                    group.waiting = false;
                    tryStart(group.resolve());
                });
                return;
            }
        }
        for (UnheldRow row : group.unheld) {
            final LinkedGroup writer = writingRows.get(row);
            if (writer != null) {
                group.waiting = true;
                writer.afterWrite.add(() -> {
                    group.waiting = false;
                    tryStart(group.resolve());
                });
                return;
            }
        }
        startLinked(group);
    }

    private void requestIn(LinkedGroup group, long pauseMillis) {
        if (group.timer) {
            return;
        }
        group.timer = true;
        loop.schedule(
                () -> {
                    group.timer = false;
                    request(group);
                },
                pauseMillis,
                TimeUnit.MILLISECONDS);
    }

    /**
     * Writes the group once all its members are taken, which may last some passes: until then a move that touches one of
     * them joins the group ({@link #link}), so at the end each is taken after its last move, and both ends of it are here.
     */
    private void startLinked(LinkedGroup group) {
        final Map<UUID, UnheldRow.Write> unheld = new LinkedHashMap<>();
        final boolean repeated = group.reconcile || isAnyToReconcile(group.members);
        try {
            if (!takeMembers(group, repeated)) {
                requestIn(group, share.pauseMillis());
                return;
            }
            for (UnheldRow row : group.unheld) {
                final UnheldRow.Write write = row.freeze(repeated);
                if (write != null) {
                    unheld.put(row.id(), write);
                }
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Linked save of {} not taken; tried again with its group", group.members, e);
            beginWrite(group);
            finishLinked(group, new SaveOutcome.Failed(e));
            return;
        }
        final List<LinkedMember> members = beginWrite(group);
        linkedMembers.withTag(REPEATED_TAG, Boolean.toString(repeated)).record(members.size());
        if (unheld.isEmpty() && members.stream().allMatch(LinkedMember::isEmpty)) {
            handBack.start(
                    members,
                    AggregateWriter.Written.builder()
                            .outcome(new SaveOutcome.Committed())
                            .changes(members.stream()
                                    .map(member -> changesOf(member.diffs()))
                                    .toList())
                            .unheld(List.of())
                            .build(),
                    outcome -> finishLinked(group, outcome));
            return;
        }
        markDirty(members);
        writer.writeLinked(
                members.stream().map(LinkedMember::toWrite).toList(),
                unheld,
                repeated,
                loop::execute,
                written -> handBack.start(members, written, outcome -> finishLinked(group, outcome)));
    }

    /**
     * As many as the loop has time for, one at least. The last saves are taken whole, for no timer may come any more, and
     * so is a group whose members move faster than they are taken.
     *
     * @return whether all of them are taken, each after the last move that touched it
     */
    private boolean takeMembers(LinkedGroup group, boolean repeated) {
        for (UUID memberId : group.members) {
            if (group.held.add(memberId)) {
                inFlight.tryBegin(memberId);
            }
        }
        final boolean whole = lastSaves || (group.takes > (MOST_TAKES * group.members.size()));
        boolean first = true;
        for (UUID memberId : group.members) {
            final Registration registration = registered.get(memberId);
            if (registration == null) {
                group.taken.remove(memberId);
                continue;
            }
            final LinkedMember taken = group.taken.get(memberId);
            if ((taken != null) && taken.isOf(registration.aggregate, repeated)) {
                continue;
            }
            if (!first && !whole && !share.isLeft()) {
                return false;
            }
            first = false;
            group.taken.put(memberId, share.spend(() -> take(registration, repeated)));
            group.takes++;
        }
        return true;
    }

    /** From here on a move that touches a member starts a group of its own, and waits for this write. */
    private List<LinkedMember> beginWrite(LinkedGroup group) {
        final List<LinkedMember> members = List.copyOf(group.taken.values());
        group.writing = true;
        group.requested = false;
        group.held.clear();
        group.taken.clear();
        group.takes = 0;
        group.members.forEach(member -> linked.remove(member, group));
        group.unheld.forEach(row -> {
            linkedRows.remove(row, group);
            writingRows.put(row, group);
        });
        return members;
    }

    private void markDirty(List<LinkedMember> members) {
        for (LinkedMember member : members) {
            if (!member.isEmpty()) {
                dirty.putIfAbsent(registered.get(member.aggregate().id()), loop.gameNow());
            }
        }
    }

    /**
     * Members written together are compared with the database all or none: a save of one of them that failed may have
     * stored the row of an entity another one has now.
     */
    private boolean isAnyToReconcile(Collection<UUID> aggregateIds) {
        return aggregateIds.stream()
                .map(registered::get)
                .anyMatch(registration -> (registration != null) && registration.reconcile);
    }

    private LinkedMember take(Registration registration, boolean reconcile) {
        final Aggregate aggregate = registration.aggregate;
        if (reconcile) {
            return LinkedMember.builder()
                    .aggregate(aggregate)
                    .frozen(aggregate.parts().stream()
                            .<AggregatePart.Frozen<?, ?>>map(AggregatePart::freeze)
                            .toList())
                    .build();
        }
        return LinkedMember.builder()
                .aggregate(aggregate)
                .diffs(diffs.withTag(AggregateWriter.AGGREGATE_TAG, aggregate.type())
                        .record(() -> aggregate.parts().stream()
                                .<PartDiff<?, ?>>map(AggregatePart::diff)
                                .toList()))
                .build();
    }

    /** A failed group is retried together, reconciled, on its own pause, a member's window or a member's save. */
    private void finishLinked(LinkedGroup group, SaveOutcome outcome) {
        askIfAway(outcome);
        final List<Runnable> afterWrite = List.copyOf(group.afterWrite);
        group.afterWrite.clear();
        // A failed group takes new members from the work that waited for the first one it lets go.
        final List<UUID> writtenMembers = List.copyOf(group.members);
        try {
            // Taken first: a failed group may merge into another, which must not hand them this outcome again.
            final List<Consumer<SaveOutcome>> waiters = List.copyOf(group.waiters);
            group.waiters.clear();
            group.unheld.forEach(row -> writingRows.remove(row, group));
            if (outcome instanceof SaveOutcome.Committed) {
                group.committed = true;
                groups.remove(group);
                commits++;
            } else {
                failedLinked(group, outcome);
            }
            // One may be a logout or the stop of the server: none waits for ever for the error of another.
            waiters.forEach(waiter -> InFlightAggregates.runIsolated(writtenMembers, () -> waiter.accept(outcome)));
        } finally {
            writtenMembers.forEach(inFlight::end);
            afterWrite.forEach(Runnable::run);
        }
    }

    private void committedLinked(LinkedMember member, List<RowChanges<?, ?>> changes) {
        final Aggregate aggregate = member.aggregate();
        for (int i = 0; i < changes.size(); i++) {
            if (member.frozen() != null) {
                reconciled(aggregate.parts().get(i), member.frozen().get(i), changes.get(i));
            } else {
                committed(aggregate.parts().get(i), changes.get(i));
            }
        }
        final Registration registration = registered.get(aggregate.id());
        if (registration != null) {
            registration.reconcile = changes.stream().anyMatch(RowChanges::refused);
            registration.failure = null;
            dirty.remove(registration);
        }
    }

    private void failedLinked(LinkedGroup group, SaveOutcome outcome) {
        group.members.forEach(id -> notCommitted(id, outcome));
        group.reconcile |= wasTried(outcome);
        group.writing = false;
        group.requested = true;
        group.notBefore = loop.gameNow() + group.pauses.nextBackOff();
        // While it was written, new groups may have linked its members and rows: each of them is gathered anew.
        final List<UUID> members = List.copyOf(group.members);
        final List<UnheldRow> unheld = List.copyOf(group.unheld);
        group.members.clear();
        group.unheld.clear();
        request(gather(group, members, unheld));
    }

    /**
     * The next save diffs against the rows the database holds: a statement beside the saves has changed them, or a
     * failure hides whether a save has. Nothing for an unregistered aggregate, which has no memory to compare.
     */
    public void reconcileNext(UUID aggregateId) {
        final Registration registration = registered.get(aggregateId);
        if (registration != null) {
            registration.reconcile = true;
        }
    }

    private void notCommitted(UUID aggregateId, SaveOutcome outcome) {
        final Registration registration = registered.get(aggregateId);
        if (registration != null && outcome instanceof SaveOutcome.Failed failed && failed.tried()) {
            registration.reconcile = true;
            registration.failure = failed.cause();
        }
    }

    // The caller holds the in-flight mark; every path ends it once the outcome is handled.
    private void start(Aggregate aggregate, CommitMode mode, Consumer<SaveOutcome> onOutcome) {
        final Registration registration = registered.get(aggregate.id());
        if (registration != null && registration.reconcile) {
            reconcile(aggregate, mode, onOutcome);
            return;
        }
        final List<PartDiff<?, ?>> changes;
        try {
            changes = diffs.withTag(AggregateWriter.AGGREGATE_TAG, aggregate.type())
                    .record(() -> aggregate.parts().stream()
                            .<PartDiff<?, ?>>map(AggregatePart::diff)
                            .toList());
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Diff of {} {} failed; it is tried again on its next save", aggregate.type(), aggregate.id(), e);
            finish(aggregate, List.of(), new SaveOutcome.Failed(e), onOutcome);
            return;
        }
        if (changes.stream().allMatch(PartDiff::isKnownToBeEmpty)) {
            finish(aggregate, changesOf(changes), new SaveOutcome.Committed(), onOutcome);
            return;
        }
        if (registration != null) {
            dirty.putIfAbsent(registration, loop.gameNow());
        }
        writer.write(
                aggregate,
                changes,
                mode,
                loop::execute,
                (outcome, written) -> finish(aggregate, written, outcome, onOutcome));
    }

    /**
     * After a failure, which may hide a commit that went through, the save diffs against the rows the database holds
     * instead of the saved-rows, which would insert those rows again.
     */
    private void reconcile(Aggregate aggregate, CommitMode mode, Consumer<SaveOutcome> onOutcome) {
        final List<AggregatePart.Frozen<?, ?>> current;
        try {
            current = aggregate.parts().stream()
                    .<AggregatePart.Frozen<?, ?>>map(AggregatePart::freeze)
                    .toList();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Rows of {} {} not taken; tried again on its next save", aggregate.type(), aggregate.id(), e);
            finish(aggregate, List.of(), new SaveOutcome.Failed(e), onOutcome);
            return;
        }
        writer.reconcile(aggregate, current, mode, loop::execute, (outcome, changes) -> {
            askIfAway(outcome);
            try {
                if (outcome instanceof SaveOutcome.Committed) {
                    commits++;
                    for (int i = 0; i < changes.size(); i++) {
                        reconciled(aggregate.parts().get(i), current.get(i), changes.get(i));
                    }
                    final Registration registration = registered.get(aggregate.id());
                    if (registration != null) {
                        registration.reconcile = changes.stream().anyMatch(RowChanges::refused);
                        registration.failure = null;
                        dirty.remove(registration);
                    }
                } else {
                    notCommitted(aggregate.id(), outcome);
                }
                onOutcome.accept(outcome);
            } finally {
                inFlight.end(aggregate.id());
            }
        });
    }

    private void finish(
            Aggregate aggregate, List<RowChanges<?, ?>> changes, SaveOutcome outcome, Consumer<SaveOutcome> onOutcome) {
        askIfAway(outcome);
        try {
            final Registration registration = registered.get(aggregate.id());
            if (outcome instanceof SaveOutcome.Committed) {
                commits++;
                for (int i = 0; i < changes.size(); i++) {
                    committed(aggregate.parts().get(i), changes.get(i));
                }
                if (registration != null) {
                    dirty.remove(registration);
                    registration.failure = null;
                }
            } else {
                notCommitted(aggregate.id(), outcome);
            }
            onOutcome.accept(outcome);
        } finally {
            inFlight.end(aggregate.id());
        }
    }

    private static List<RowChanges<?, ?>> changesOf(List<PartDiff<?, ?>> diffs) {
        return diffs.stream().<RowChanges<?, ?>>map(PartDiff::changes).toList();
    }

    // The changes at a part's index are that part's own changes(), so their types are the part's.
    @SuppressWarnings("unchecked")
    private static <K, R> void committed(AggregatePart<K, R> part, RowChanges<?, ?> changes) {
        part.committed((RowChanges<K, R>) changes);
    }

    // Same as committed: the changes at a part's index are that part's own.
    @SuppressWarnings("unchecked")
    private static <K, R> void reconciled(
            AggregatePart<K, R> part, AggregatePart.Frozen<?, ?> written, RowChanges<?, ?> changes) {
        part.reconciled((AggregatePart.Frozen<K, R>) written, (RowChanges<K, R>) changes);
    }

    private static final class Registration {
        private final Aggregate aggregate;
        private long due;
        private ScheduledFuture<?> timer;
        private boolean reconcile;
        /** Of the last save that was tried, null once one has committed. */
        private Throwable failure;

        private Registration(Aggregate aggregate, long due) {
            this.aggregate = aggregate;
            this.due = due;
        }

        private Aggregate aggregate() {
            return aggregate;
        }
    }

    private static final class Move {
        private final Set<UUID> members = new LinkedHashSet<>();
        private final Set<UnheldRow> unheld = new LinkedHashSet<>();
    }
}
