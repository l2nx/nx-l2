/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.value;

import app.l2nx.engine.core.persistence.ScheduledRetry;
import java.util.concurrent.Executor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;

/**
 * An unknown outcome is looked up by its key after the pauses of {@link ScheduledRetry} until the database answers, so
 * every submission ends in one call of its {@link ValueOutcomeHandler}.
 */
@Slf4j
@RequiredArgsConstructor
public class ValueTransactionSubmitter {
    private final ValueTransactions transactions;
    private final TaskScheduler scheduler;

    /** Every outcome, the lookups' included, is handled on {@code loop}. */
    public <R> void submit(ValueTransaction<R> transaction, Executor loop, ValueOutcomeHandler<R> handler) {
        transactions.submit(transaction, loop, outcome -> {
            switch (outcome) {
                case ValueOutcome.Committed<R> committed -> handler.committed(committed.result());
                case ValueOutcome.Replayed<R> replayed -> handler.replayed(replayed.subjectId(), replayed.movements());
                case ValueOutcome.Refused<R> refused -> handler.refused(refused.reason(), refused.param());
                case ValueOutcome.Failed<R> failed -> handler.failed();
                case ValueOutcome.Unknown<R> unknown -> {
                    final String work = "Lookup of " + transaction.type() + " " + transaction.idempotencyKey();
                    lookup(transaction, loop, handler, new ScheduledRetry(scheduler, work));
                }
            }
        });
    }

    // The rows may have moved, so the caller's reservations stay: a save of memory would overwrite them.
    private <R> void lookup(
            ValueTransaction<R> transaction, Executor loop, ValueOutcomeHandler<R> handler, ScheduledRetry retry) {
        transactions.lookup(transaction.type(), transaction.idempotencyKey(), loop, resolved -> {
            switch (resolved) {
                case ValueOutcome.Replayed<Void> replayed ->
                    handler.replayed(replayed.subjectId(), replayed.movements());
                case ValueOutcome.Committed<Void> committed -> {
                    log.error(
                            "Lookup of {} {} answered a commit, which only a submission does",
                            transaction.type(),
                            transaction.idempotencyKey());
                    handler.failed();
                }
                case ValueOutcome.Failed<Void> failed -> handler.failed();
                case ValueOutcome.Refused<Void> refused -> handler.failed();
                case ValueOutcome.Unknown<Void> still ->
                    retry.again(() -> lookup(transaction, loop, handler, retry), still.cause());
            }
        });
    }
}
