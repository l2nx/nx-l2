/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.PersistenceProperties;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WriteBehindSystemTest {
    // Due two seconds into its window: the offset is the id's low bits modulo the window, in milliseconds.
    private static final UUID AGGREGATE_ID = new UUID(1, 2_000);

    private final ManualGameClock clock = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Loop loop = WorldLoopExtension.newLoop(clock);
    private final Queue<Runnable> executor = new ArrayDeque<>();
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final WriteBehindSystem system = new WriteBehindSystem(
            new AggregateWriter(
                    mock(JdbcTemplate.class), mock(PlatformTransactionManager.class), executor::add, registry),
            new PersistenceProperties(
                    Duration.ofSeconds(30), Duration.ofMillis(5), Duration.ofSeconds(60), Duration.ofSeconds(140)),
            registry);
    private final List<UUID> written = new ArrayList<>();
    private boolean failing;

    private Loop previous;

    private record TestAggregate(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
        @Override
        public String type() {
            return "test";
        }
    }

    private final class RecordingWriter implements PartWriter<Integer> {
        private final UUID aggregateId;

        private RecordingWriter(UUID aggregateId) {
            this.aggregateId = aggregateId;
        }

        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            if (failing) {
                throw new IllegalStateException("database down");
            }
            written.add(aggregateId);
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    @BeforeEach
    void installOnAWorldOfItsOwn() {
        previous = WorldPartition.swap(loop);
        loop.execute(() -> {
            system.install(loop);
            WorldPartition.writeBehind()
                    .register(new TestAggregate(
                            AGGREGATE_ID,
                            List.of(new AggregatePart<>(
                                    "test_rows",
                                    Map.of("level", 1),
                                    () -> Map.of("level", 2),
                                    new RecordingWriter(AGGREGATE_ID),
                                    held -> Map.of("level", 1)))));
        });
        loop.runPass(clock.gameMillis());
    }

    @AfterEach
    void restore() {
        WorldPartition.swap(previous);
    }

    /** One pass a second up to {@code seconds}, each running the writes the pass before started. */
    private void passUntil(long seconds) {
        while (clock.wallClock().millis() - WorldLoopExtension.WALL_START.toEpochMilli() < seconds * 1_000) {
            clock.advance(Duration.ofSeconds(1));
            loop.runPass(clock.gameMillis());
            while (!executor.isEmpty()) {
                executor.poll().run();
            }
            loop.runPass(clock.gameMillis());
        }
    }

    @Nested
    class Install {
        @Test
        void install_shouldSaveAnAggregate_whenItsWindowEnds() {
            passUntil(1);
            assertThat(written).isEmpty();

            passUntil(2);
            assertThat(written).containsExactly(AGGREGATE_ID);
        }

        @Test
        void install_shouldPublishTheUnsavedAge_everySecond() {
            failing = true;

            passUntil(32);

            assertThat(registry.get(WriteBehind.UNSAVED_AGE).timeGauge().value(TimeUnit.SECONDS))
                    .isEqualTo(30);
        }
    }
}
