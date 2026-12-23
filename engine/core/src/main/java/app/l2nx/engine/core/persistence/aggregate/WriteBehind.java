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
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.Builder;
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

    private final AggregateWriter writer;
    private final InFlightAggregates inFlight;
    private final Loop loop;
    private final long intervalMillis;
    private final MeterProvider<Timer> diffs;
    private final MeterProvider<DistributionSummary> linkedMembers;
    private final Map<UUID, Registration> registered = new HashMap<>();
    // Value: dirty since. Insertion order keeps the oldest first.
    private final LinkedHashMap<Registration, Long> dirty = new LinkedHashMap<>();
    private final Map<UUID, Linked> linked = new HashMap<>();
    private final Map<UnheldRow, Linked> linkedRows = new HashMap<>();
    // A row written again waits for the group writing it now, whose commit hands the row its version.
    private final Map<UnheldRow, Linked> writingRows = new HashMap<>();
    private final Set<Linked> groups = new LinkedHashSet<>();
    // The groups this pass linked: they start once the pass has run its work, so each holds its whole move.
    private final Set<Linked> linking = new LinkedHashSet<>();
    private Move move;
    private boolean lastSaves;
    private boolean noNewGroups;
    // Of the last saves: who is not committed yet, with the failure of the last try, null before one.
    private final Map<UUID, Throwable> uncommitted = new LinkedHashMap<>();
    private Throwable lastFailure;
    private long commits;
    private boolean windowsEnded;

    public WriteBehind(
            AggregateWriter writer, InFlightAggregates inFlight, Loop loop, Duration interval, MeterRegistry registry) {
        this.writer = writer;
        this.inFlight = inFlight;
        this.loop = loop;
        this.intervalMillis = interval.toMillis();
        this.diffs = Timer.builder(DIFF)
                .description("What the loop does for the diff of an aggregate: the snapshots and the small parts")
                .withRegistry(registry);
        this.linkedMembers = DistributionSummary.builder(LINKED_MEMBERS)
                .description("Aggregates whose rows one pass takes for one linked save")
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
        final Linked group = linked.get(aggregateId);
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
     * merges with every group not yet writing that shares one of them; unregistered ids are dropped at start.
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
        final Linked group = new Linked(loop.gameNow());
        groups.add(group);
        linking.add(group);
        final Linked joined = gather(group, aggregateIds, unheld);
        unheld.forEach(row -> replace(joined.unheld, row));
    }

    /**
     * The only way into a group: whoever another group holds brings all of it along, so no aggregate or row is ever in
     * two of them. A row another group holds keeps its instance there.
     *
     * @return the group that holds them all
     */
    private Linked gather(Linked group, Collection<UUID> aggregateIds, Collection<UnheldRow> unheld) {
        Linked gathered = group;
        for (UUID aggregateId : aggregateIds) {
            final Linked other = linked.get(aggregateId);
            if (other == null) {
                gathered.members.add(aggregateId);
                linked.put(aggregateId, gathered);
            } else if (other != gathered) {
                gathered = merge(other, gathered);
            }
        }
        for (UnheldRow row : unheld) {
            final Linked other = linkedRows.get(row);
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

    /** Whether the aggregate waits in a group not yet writing: a value transaction now would commit part of a move. */
    public boolean isLinked(UUID aggregateId) {
        return linked.containsKey(aggregateId);
    }

    // A linked aggregate is refused: the value transaction would commit its end of a move without the other one.
    @Override
    public void hold(Set<UUID> aggregateIds, Runnable held, Runnable refused) {
        if (aggregateIds.stream().anyMatch(id -> isLinked(id) || inFlight.isInFlight(id))) {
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
                members.stream().map(LinkedMember::toWrite).toList(), Map.of(), repeated, loop::execute, written -> {
                    if (taken(members, written) instanceof SaveOutcome.Committed) {
                        held.run();
                        return;
                    }
                    aggregateIds.forEach(this::reconcileNext);
                    end(aggregateIds);
                    refused.run();
                });
    }

    // Memory that did not take the commit is reconciled; an exception would leave the aggregates in flight for ever.
    private SaveOutcome taken(List<LinkedMember> members, AggregateWriter.Written written) {
        if (!(written.outcome() instanceof SaveOutcome.Committed)) {
            return written.outcome();
        }
        try {
            for (int i = 0; i < members.size(); i++) {
                committedLinked(members.get(i), written.changes().get(i));
            }
            written.unheld().forEach(Runnable::run);
            return written.outcome();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("A committed save did not reach memory", e);
            return new SaveOutcome.Failed(e);
        }
    }

    @Override
    public void end(Set<UUID> aggregateIds) {
        aggregateIds.forEach(inFlight::end);
    }

    /** A linked aggregate joins its group: its outcome is the group's. */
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
        lastSaves = true;
        final List<Aggregate> aggregates = aggregates();
        final Runnable committed = onLastOf(aggregates.size() + groups.size(), () -> commitMoves(whenAllCommitted));
        if (aggregates.isEmpty() && groups.isEmpty()) {
            whenAllCommitted.run();
            return;
        }
        final List<Linked> waiting = List.copyOf(groups);
        aggregates.forEach(aggregate -> uncommitted.put(aggregate.id(), null));
        aggregates.forEach(aggregate -> saveUntilCommitted(aggregate, ScheduledRetry.pauses(), committed));
        waiting.forEach(group -> untilCommitted(group, committed));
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
            final String rows = unsavedRows(aggregate);
            if (!rows.isEmpty()) {
                unsaved.add(Unsaved.builder()
                        .type(aggregate.type())
                        .id(aggregate.id())
                        .rows(rows)
                        .failure(uncommitted.get(aggregate.id()))
                        .build());
            }
        }
        for (Linked group : groups) {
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

    private static String unsavedRows(Aggregate aggregate) {
        try {
            return aggregate.parts().stream()
                    .map(WriteBehind::unsavedRows)
                    .filter(rows -> !rows.isEmpty())
                    .collect(Collectors.joining(", "));
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            return "that cannot be read: " + e;
        }
    }

    private static <K, R> String unsavedRows(AggregatePart<K, R> part) {
        final RowChanges<K, R> changes = part.changes();
        final List<K> keys = new ArrayList<>(changes.inserts().keySet());
        keys.addAll(changes.updates().keySet());
        keys.addAll(changes.deletes().keySet());
        return keys.isEmpty() ? "" : part.table() + " " + keys;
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
        for (Linked group : groups) {
            oldest = Math.min(oldest, group.linkedAt);
        }
        return Duration.ofMillis(now - oldest);
    }

    // A failed group retries on its own pauses and may merge into another meanwhile: the wait follows it.
    private void untilCommitted(Linked group, Runnable committed) {
        final Linked target = group.resolve();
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
            uncommitted.put(aggregate.id(), lastFailure);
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
            final Linked group = linked.get(aggregate.id());
            if (group != null) {
                group.waiters.add(onOutcome);
                request(group);
                return;
            }
            inFlight.tryBegin(aggregate.id());
            start(aggregate, mode, onOutcome);
        });
    }

    private void startLinking() {
        final List<Linked> started = List.copyOf(linking);
        linking.clear();
        started.forEach(this::request);
    }

    /** Both are groups that {@link #linked} and {@link #linkedRows} name for all they hold. */
    private Linked merge(Linked into, Linked from) {
        into.members.addAll(from.members);
        from.members.forEach(member -> linked.put(member, into));
        into.unheld.addAll(from.unheld);
        from.unheld.forEach(row -> linkedRows.put(row, into));
        into.waiters.addAll(from.waiters);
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

    private void request(Linked group) {
        final Linked target = group.resolve();
        if (target.committed) {
            return;
        }
        target.requested = true;
        tryStart(target);
    }

    private void tryStart(Linked group) {
        if (noNewGroups || group.writing || group.waiting || !group.requested || linking.contains(group)) {
            return;
        }
        final long now = loop.gameNow();
        if (now < group.notBefore) {
            if (!group.timer) {
                group.timer = true;
                loop.schedule(
                        () -> {
                            group.timer = false;
                            request(group);
                        },
                        group.notBefore - now,
                        TimeUnit.MILLISECONDS);
            }
            return;
        }
        for (UUID member : group.members) {
            if (inFlight.isInFlight(member)) {
                group.waiting = true;
                inFlight.whenIdle(member, () -> {
                    group.waiting = false;
                    tryStart(group.resolve());
                });
                return;
            }
        }
        for (UnheldRow row : group.unheld) {
            final Linked writer = writingRows.get(row);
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

    private void startLinked(Linked group) {
        group.writing = true;
        group.requested = false;
        group.members.forEach(member -> linked.remove(member, group));
        group.unheld.forEach(row -> {
            linkedRows.remove(row, group);
            writingRows.put(row, group);
        });
        group.members.forEach(inFlight::tryBegin);
        final List<LinkedMember> members = new ArrayList<>(group.members.size());
        final Map<UUID, UnheldRow.Write> unheld = new LinkedHashMap<>();
        final boolean repeated = group.reconcile || isAnyToReconcile(group.members);
        try {
            for (UUID memberId : group.members) {
                final Registration registration = registered.get(memberId);
                if (registration != null) {
                    members.add(take(registration, repeated));
                }
            }
            linkedMembers.withTag(REPEATED_TAG, Boolean.toString(repeated)).record(members.size());
            for (UnheldRow row : group.unheld) {
                final UnheldRow.Write write = row.freeze(repeated);
                if (write != null) {
                    unheld.put(row.id(), write);
                }
            }
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("Linked save of {} not taken; tried again with its group", group.members, e);
            finishLinked(group, List.of(), AggregateWriter.Written.failed(e));
            return;
        }
        if (unheld.isEmpty() && members.stream().allMatch(LinkedMember::isEmpty)) {
            finishLinked(
                    group,
                    members,
                    AggregateWriter.Written.builder()
                            .outcome(new SaveOutcome.Committed())
                            .changes(members.stream()
                                    .map(member -> changesOf(member.diffs()))
                                    .toList())
                            .unheld(List.of())
                            .build());
            return;
        }
        markDirty(members);
        writer.writeLinked(
                members.stream().map(LinkedMember::toWrite).toList(),
                unheld,
                repeated,
                loop::execute,
                written -> finishLinked(group, members, written));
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
    private void finishLinked(Linked group, List<LinkedMember> members, AggregateWriter.Written written) {
        final List<Runnable> afterWrite = List.copyOf(group.afterWrite);
        group.afterWrite.clear();
        // A failed group takes new members from the work that waited for the first one it lets go.
        final List<UUID> writtenMembers = List.copyOf(group.members);
        try {
            // Taken first: a failed group may merge into another, which must not hand them this outcome again.
            final List<Consumer<SaveOutcome>> waiters = List.copyOf(group.waiters);
            group.waiters.clear();
            group.unheld.forEach(row -> writingRows.remove(row, group));
            final SaveOutcome outcome = taken(members, written);
            if (outcome instanceof SaveOutcome.Committed) {
                group.committed = true;
                groups.remove(group);
                commits++;
            } else {
                failedLinked(group);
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
            dirty.remove(registration);
        }
    }

    private void failedLinked(Linked group) {
        group.members.forEach(this::reconcileNext);
        group.reconcile = true;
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
            try {
                if (outcome instanceof SaveOutcome.Committed) {
                    commits++;
                    for (int i = 0; i < changes.size(); i++) {
                        reconciled(aggregate.parts().get(i), current.get(i), changes.get(i));
                    }
                    final Registration registration = registered.get(aggregate.id());
                    if (registration != null) {
                        registration.reconcile = changes.stream().anyMatch(RowChanges::refused);
                        dirty.remove(registration);
                    }
                }
                onOutcome.accept(outcome);
            } finally {
                inFlight.end(aggregate.id());
            }
        });
    }

    private void finish(
            Aggregate aggregate, List<RowChanges<?, ?>> changes, SaveOutcome outcome, Consumer<SaveOutcome> onOutcome) {
        try {
            final Registration registration = registered.get(aggregate.id());
            if (outcome instanceof SaveOutcome.Committed) {
                commits++;
                for (int i = 0; i < changes.size(); i++) {
                    committed(aggregate.parts().get(i), changes.get(i));
                }
                if (registration != null) {
                    dirty.remove(registration);
                }
            } else if (registration != null) {
                registration.reconcile = true;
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

        private Registration(Aggregate aggregate, long due) {
            this.aggregate = aggregate;
            this.due = due;
        }

        private Aggregate aggregate() {
            return aggregate;
        }
    }

    private static final class Linked {
        private final Set<UUID> members = new LinkedHashSet<>();
        private final Set<UnheldRow> unheld = new LinkedHashSet<>();
        private final List<Consumer<SaveOutcome>> waiters = new ArrayList<>();
        private final List<Runnable> afterWrite = new ArrayList<>();
        private BackOffExecution pauses = ScheduledRetry.pauses();
        private long linkedAt;
        private long notBefore;
        private boolean timer;
        private boolean requested;
        private boolean waiting;
        private boolean writing;
        private boolean committed;
        private boolean reconcile;
        private Linked mergedInto;

        private Linked(long linkedAt) {
            this.linkedAt = linkedAt;
        }

        private Linked resolve() {
            Linked group = this;
            while (group.mergedInto != null) {
                group = group.mergedInto;
            }
            return group;
        }
    }

    private static final class Move {
        private final Set<UUID> members = new LinkedHashSet<>();
        private final Set<UnheldRow> unheld = new LinkedHashSet<>();
    }

    @Builder(toBuilder = true)
    private record LinkedMember(
            Aggregate aggregate, List<PartDiff<?, ?>> diffs, List<AggregatePart.Frozen<?, ?>> frozen) {
        private boolean isEmpty() {
            return (frozen == null) && diffs.stream().allMatch(PartDiff::isKnownToBeEmpty);
        }

        private AggregateWriter.Member toWrite() {
            return frozen == null
                    ? AggregateWriter.Member.diffed(aggregate, diffs)
                    : AggregateWriter.Member.reconciled(aggregate, frozen);
        }
    }
}
