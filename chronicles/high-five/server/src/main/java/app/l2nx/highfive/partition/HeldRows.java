/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.springframework.util.backoff.BackOffExecution;

/**
 * Rows of several aggregates that change in one commit beside their own saves, wherever the characters among them are:
 * nobody else writes them meanwhile, and nobody enters the game with what was there before.
 */
@SingleWriter
public final class HeldRows {
    private HeldRows() {}

    /**
     * @param work as the log names it
     * @param decide asked once nobody else writes them, maybe much later: changes the memory and gives the statements, which
     *     run off the loop, or {@code null} when nothing is to change any more
     * @param written whether the statements have committed; on the loop, while the rows are still held
     */
    public static void change(
            BackgroundQueries queries,
            String work,
            Set<UUID> ids,
            Supplier<Runnable> decide,
            Consumer<Boolean> written) {
        WorldPartition.assertOwner();
        attempt(new Change(queries, work, ids, decide, written, ScheduledRetry.pauses()));
    }

    private static void attempt(Change change) {
        final LoadedCharacters loaded = WorldPartition.loadedCharacters();
        final InFlightAggregates inFlight = WorldPartition.inFlightAggregates();
        final Runnable again = () -> attempt(change);
        for (UUID id : change.ids()) {
            // It would come into memory with the rows from before.
            if (loaded.isLoading(id)) {
                loaded.whenLoaded(id, again);
                return;
            }
            if (inFlight.isInFlight(id)) {
                inFlight.whenIdle(id, again);
                return;
            }
        }
        // Refused when one of them waits in a group of saves, or when a save has failed.
        WorldPartition.writeBehind()
                .hold(
                        change.ids(),
                        () -> held(change),
                        () -> WorldPartition.loop()
                                .schedule(again, change.pauses().nextBackOff(), TimeUnit.MILLISECONDS));
    }

    private static void held(Change change) {
        boolean writing = false;
        try {
            final Runnable statements = change.decide().get();
            if (statements == null) {
                return;
            }
            change.queries()
                    .runUntilCommitted(
                            change.work(),
                            () -> {
                                statements.run();
                                return change;
                            },
                            WorldPartition::offer,
                            _ -> end(change, true),
                            _ -> end(change, false));
            writing = true;
        } finally {
            if (!writing) {
                WorldPartition.writeBehind().end(change.ids());
            }
        }
    }

    private static void end(Change change, boolean committed) {
        final WriteBehind writeBehind = WorldPartition.writeBehind();
        try {
            change.written().accept(committed);
            if (committed) {
                // Its saved rows are those from before, and its memory may have changed again meanwhile.
                change.ids().forEach(writeBehind::reconcileNext);
            }
        } finally {
            writeBehind.end(change.ids());
        }
    }

    private record Change(
            BackgroundQueries queries,
            String work,
            Set<UUID> ids,
            Supplier<Runnable> decide,
            Consumer<Boolean> written,
            BackOffExecution pauses) {}
}
