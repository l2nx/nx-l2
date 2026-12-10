/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LinkedRecordTest {
    private final List<String> events = new ArrayList<>();
    private final UUID characterId = EntityIds.next();

    private record Character(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "character";
        }
    }

    private final class Recording implements PartWriter<Integer> {
        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            events.add("character");
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    @BeforeEach
    void registerCharacter() {
        final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(_ -> {
            events.add("begin");
            return mock(TransactionStatus.class);
        });
        doAnswer(_ -> events.add("commit")).when(transactions).commit(any());
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .register(new Character(
                        characterId,
                        List.of(new AggregatePart<>(
                                "levels",
                                Map.of("level", 1),
                                () -> Map.of("level", 2),
                                new Recording(),
                                held -> Map.of())))));
    }

    @Nested
    class Write {
        @Test
        void write_shouldCommitTheRecordWithTheCharacter_whenWrittenInsideAMove() {
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().move(() -> {
                WorldPartition.writeBehind().link(List.of(characterId), List.of());
                LinkedRecord.write("castle treasury", 1, () -> events.add("treasury"));
            }));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(events).containsExactly("begin", "character", "treasury", "commit");
        }

        @Test
        void write_shouldWriteTheRecordAtOnce_outsideAMove() {
            WorldLoopExtension.runInPass(() -> LinkedRecord.write("castle treasury", 1, () -> events.add("treasury")));

            assertThat(events).containsExactly("treasury");
        }
    }
}
