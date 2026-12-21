/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.TransactionSystemException;

/**
 * The transactions of the bound world's write-behind in the order they ran: {@code begin}, what was written, {@code
 * commit}. A failed commit leaves no {@code commit}.
 */
public final class TransactionRecorder {
    private final List<String> events = new ArrayList<>();
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);

    /** Replaces the write-behind of the bound world: aggregates are registered after it. */
    public static TransactionRecorder install() {
        final TransactionRecorder recorder = new TransactionRecorder();
        when(recorder.transactions.getTransaction(any())).thenAnswer(_ -> {
            recorder.record("begin");
            return mock(TransactionStatus.class);
        });
        doAnswer(_ -> recorder.events.add("commit")).when(recorder.transactions).commit(any());
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                mock(JdbcTemplate.class), recorder.transactions, Runnable::run, new SimpleMeterRegistry()));
        return recorder;
    }

    public void failTheNextCommit() {
        doThrow(new TransactionSystemException("connection lost"))
                .doAnswer(_ -> events.add("commit"))
                .when(transactions)
                .commit(any());
    }

    public void record(String event) {
        events.add(event);
    }

    public List<String> events() {
        return List.copyOf(events);
    }

    /** Registers an aggregate of one row, stored as it is now; a write of it is recorded as its name and value. */
    public void register(UUID id, String name, Supplier<Long> current) {
        WorldLoopExtension.runInPass(() -> {
            final Map<String, Long> stored = Map.of(name, current.get());
            WorldPartition.writeBehind()
                    .register(new Recorded(
                            id,
                            List.of(new AggregatePart<>(
                                    name,
                                    stored,
                                    () -> Map.of(name, current.get()),
                                    new RecordingWriter(this, name),
                                    _ -> stored))));
        });
    }

    private record Recorded(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "recorded";
        }
    }

    private record RecordingWriter(TransactionRecorder recorder, String name) implements PartWriter<Long> {
        @Override
        public List<Long> insert(List<Long> rows) {
            return update(rows);
        }

        @Override
        public List<Long> update(List<Long> rows) {
            recorder.record(name + " " + rows.getFirst());
            return rows;
        }

        @Override
        public void delete(Collection<Long> rows) {}
    }
}
