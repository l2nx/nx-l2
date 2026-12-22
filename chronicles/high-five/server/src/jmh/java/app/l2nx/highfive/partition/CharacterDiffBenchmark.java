/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.RowChanges;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/**
 * The diff a periodic save of a heavy character runs on the world loop: each part builds its rows from the live player
 * and compares them with its saved-rows. Run from the datapack directory, as the engine reads {@code ./data}.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 10, time = 1)
@Fork(2)
@org.openjdk.jmh.annotations.State(Scope.Thread)
public class CharacterDiffBenchmark {
    @Param({"0", "10"})
    public int changedRows;

    @Param({"items", "character_skills", "character_shortcuts", "character_quests", "character_macros"})
    public String table;

    private CharacterFixture fixture;
    private List<AggregatePart<?, ?>> parts;

    @Setup
    public void setUp() {
        fixture = new CharacterFixture(200, 200, 800);
        fixture.open();
        parts = fixture.savedParts();
        if (changedRows > 0) {
            fixture.change();
        }

        final int changed = changed(diff());
        if (changed != changedRows) {
            throw new IllegalStateException("The fixture has " + changed + " changed rows, not " + changedRows);
        }
    }

    @TearDown
    public void tearDown() {
        fixture.close();
    }

    @Benchmark
    public List<RowChanges<?, ?>> diff() {
        return parts.stream().<RowChanges<?, ?>>map(AggregatePart::changes).toList();
    }

    /** One table alone: its share of the whole is lost in the noise of {@link #diff}. */
    @Benchmark
    public RowChanges<?, ?> diffTable() {
        for (AggregatePart<?, ?> part : parts) {
            if (table.equals(part.table())) {
                return part.changes();
            }
        }
        throw new IllegalStateException("No table " + table);
    }

    private static int changed(List<RowChanges<?, ?>> changes) {
        return changes.stream()
                .mapToInt(change -> change.inserts().size()
                        + change.updates().size()
                        + change.deletes().size())
                .sum();
    }
}
