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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;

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
    private final Runnable whenOver;
    private final long startedAt = loop.gameNow();
    private final ScheduledFuture<?> timer;

    private long progressAt = startedAt;
    private long reportedAt = startedAt;
    private long committed;
    private int transactions = Integer.MAX_VALUE;
    private boolean closed;
    private boolean over;

    /** @param whenOver on the loop, once the unsaved rows are in the log */
    LastSavesLimit(PersistenceProperties limits, Runnable whenOver) {
        this.limits = limits;
        this.whenOver = whenOver;
        timer = loop.scheduleAtFixedRate(this::check, CHECK_MILLIS, CHECK_MILLIS, TimeUnit.MILLISECONDS);
    }

    /** A step of the stop that has waited: it comes too late once the stop has gone on without it. */
    Runnable unlessOver(Runnable step) {
        return () -> {
            if (!over) {
                step.run();
            }
        };
    }

    void end() {
        timer.cancel(false);
    }

    private void check() {
        final long now = loop.gameNow();
        noteProgress(now);
        final long stalled = now - progressAt;
        final long waited = now - startedAt;
        final long total = limits.lastSavesTimeout().toMillis();
        if (!closed && ((stalled >= limits.lastSavesStallTimeout().toMillis()) || (waited >= total))) {
            closed = true;
            writeBehind.endLastSaves();
        }
        // The database may still say how those end that it has.
        if (closed && (writeBehind.inDatabase().isEmpty() || (waited >= total))) {
            giveUp(waited);
        } else if ((now - reportedAt) >= REPORT_MILLIS) {
            reportedAt = now;
            log.info(waitingFor(total - waited));
        }
    }

    /** Before and after the saves the stop waits for transactions of their own, as those of a mail. */
    private void noteProgress(long now) {
        final int running = inFlight.aggregates().size();
        final boolean lessRunning = (writeBehind.lastSavesLeft() == 0) && (running < transactions);
        if (lessRunning || (writeBehind.lastSavesCommitted() > committed)) {
            progressAt = now;
        }
        transactions = running;
        committed = writeBehind.lastSavesCommitted();
    }

    String waitingFor(long leftMillis) {
        final int saves = writeBehind.lastSavesLeft();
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
                        + " saved",
                TimeUnit.MILLISECONDS.toSeconds(waited),
                TimeUnit.MILLISECONDS.toSeconds(loop.gameNow() - progressAt),
                unsaved.size());
        whenOver.run();
    }

    /** One line for each holder. */
    List<String> unsaved() {
        final Set<UUID> unanswered = writeBehind.inDatabase();
        final List<String> lines = new ArrayList<>();
        for (Unsaved left : writeBehind.unsaved()) {
            lines.add("%s: %s %s, %s; the last failure: %s"
                    .formatted(
                            unanswered.contains(left.id()) ? "The outcome is unknown" : "Not saved",
                            left.type(),
                            left.id(),
                            left.rows(),
                            left.failure() == null ? "none" : causeOf(left.failure())));
        }
        if (writeBehind.lastSavesLeft() == 0) {
            inFlight.aggregates()
                    .forEach(id -> lines.add("The outcome is unknown: a transaction that changes rows of " + id));
        }
        return lines;
    }

    private static String causeOf(Throwable failure) {
        return NestedExceptionUtils.getMostSpecificCause(failure).toString();
    }
}
