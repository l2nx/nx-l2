/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.engine.core.persistence.aggregate.Unsaved;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.TransactionSystemException;

/**
 * How long a stop waits for the database: as long as saves commit, up to a ceiling. Then it names what is not stored and goes
 * on. Whoever watches the log sees every few seconds how much is left, and does not kill a server that is about to finish.
 */
@Slf4j
final class LastSavesLimit {
    private static final long CHECK_MILLIS = 1_000;
    private static final long REPORT_MILLIS = 5_000;

    private final Loop loop = WorldPartition.loop();
    private final WriteBehind writeBehind = WorldPartition.writeBehind();
    private final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
    private final PersistenceProperties limits;
    private final IntConsumer whenOver;
    private final long startedAt = loop.gameNow();
    private final ScheduledFuture<?> timer;

    private long progressAt = startedAt;
    private long reportedAt = startedAt;
    private long commits = writeBehind.commits();
    private boolean closed;
    private boolean over;

    /** @param whenOver on the loop with the number of holders the log has just named */
    LastSavesLimit(PersistenceProperties limits, IntConsumer whenOver) {
        this.limits = limits;
        this.whenOver = whenOver;
        timer = loop.scheduleAtFixedRate(this::check, CHECK_MILLIS, CHECK_MILLIS, TimeUnit.MILLISECONDS);
    }

    /** A step of the stop that has waited comes too late then: the stop has gone on without it. */
    boolean isOver() {
        return over;
    }

    void end() {
        timer.cancel(false);
    }

    private void check() {
        final long now = loop.gameNow();
        if (writeBehind.commits() > commits) {
            commits = writeBehind.commits();
            progressAt = now;
        }
        final long stalled = now - progressAt;
        final long waited = now - startedAt;
        final long total = limits.lastSavesTimeout().toMillis();
        if (!closed && ((stalled >= limits.lastSavesStallTimeout().toMillis()) || (waited >= total))) {
            closed = true;
            writeBehind.endLastSaves();
        }
        // The database may still say how the saves end that it has.
        if (closed && (writeBehind.inDatabase().isEmpty() || (waited >= total))) {
            giveUp(waited);
        } else if ((now - reportedAt) >= REPORT_MILLIS) {
            reportedAt = now;
            log.info(waitingFor(total - waited));
        }
    }

    String waitingFor(long leftMillis) {
        final int saves = writeBehind.lastSavesLeft();
        final int transactions = inFlight.aggregates().size();
        final Throwable failure = writeBehind.lastFailure();
        return "The stop waits for %d %s, at most %d s more%s"
                .formatted(
                        saves > 0 ? saves : transactions,
                        saves > 0 ? "saves" : "transactions",
                        TimeUnit.MILLISECONDS.toSeconds(leftMillis),
                        failure == null ? "" : "; the last failure: " + causeOf(failure));
    }

    private void giveUp(long waited) {
        over = true;
        end();
        final List<String> unsaved = unsaved();
        unsaved.forEach(log::error);
        log.error(
                "The stop gives up on the database after {} s, {} of them without a commit: {} holders of rows are not known to be"
                        + " saved; the last failure: {}",
                TimeUnit.MILLISECONDS.toSeconds(waited),
                TimeUnit.MILLISECONDS.toSeconds(loop.gameNow() - progressAt),
                unsaved.size(),
                writeBehind.lastFailure() == null ? "none" : causeOf(writeBehind.lastFailure()));
        whenOver.accept(unsaved.size());
    }

    /** One line for each holder. */
    List<String> unsaved() {
        final Set<UUID> open = writeBehind.inDatabase();
        final Set<UUID> named = new HashSet<>();
        final List<String> lines = new ArrayList<>();
        for (Unsaved left : writeBehind.unsaved()) {
            named.add(left.id());
            lines.add("%s: %s %s, %s; the last failure: %s"
                    .formatted(
                            open.contains(left.id()) || mayHaveCommitted(left.failure())
                                    ? "The outcome is unknown"
                                    : "Not saved",
                            left.type(),
                            left.id(),
                            left.rows(),
                            left.failure() == null ? "none of its own" : causeOf(left.failure())));
        }
        inFlight.aggregates().stream()
                .filter(id -> !named.contains(id))
                .forEach(id -> lines.add("The outcome is unknown: a transaction that changes rows of " + id));
        return lines;
    }

    /** The connection was lost: maybe after the database had taken the commit. */
    private static boolean mayHaveCommitted(Throwable failure) {
        return (failure instanceof DataAccessResourceFailureException)
                || (failure instanceof TransactionSystemException);
    }

    private static String causeOf(Throwable failure) {
        return NestedExceptionUtils.getMostSpecificCause(failure).toString();
    }
}
