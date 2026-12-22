/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;

/** Lets a benchmark of another package measure code of its package on a world loop of its own. */
public final class BenchmarkLoop {
    private BenchmarkLoop() {}

    /** @return the one before, to put back */
    public static Loop swap(Loop next) {
        return WorldPartition.swap(next);
    }

    /** For code that marks an aggregate as changed: nothing is registered, so nothing is written. */
    public static void installWriteBehind(Loop loop) {
        WorldPartition.install(new WriteBehind(
                null, WorldPartition.inFlightAggregates(), loop, Duration.ofDays(1), new SimpleMeterRegistry()));
    }
}
