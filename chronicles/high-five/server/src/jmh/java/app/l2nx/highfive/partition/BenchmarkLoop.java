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

    /** As the server does: what is told in it is handed to the event loops together. */
    public static void runInPass(Runnable work) {
        final Loop loop = WorldPartition.loop();
        loop.execute(work);
        loop.runPass(loop.getPassTime());
    }

    /** For code that marks an aggregate as changed: nothing is registered, so nothing is written. */
    public static void installWriteBehind(Loop loop) {
        WorldPartition.install(new WriteBehind(
                null, WorldPartition.inFlightAggregates(), loop, Duration.ofDays(1), new SimpleMeterRegistry()));
    }
}
