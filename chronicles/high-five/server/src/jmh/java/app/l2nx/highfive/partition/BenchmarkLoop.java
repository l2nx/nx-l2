/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.persistence.aggregate.WriteBehind;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.time.Duration;

/** Lets a benchmark of another package measure code of its package on a world loop of its own. */
public final class BenchmarkLoop {
    private BenchmarkLoop() {}

    /** @return the one before, to put back */
    public static Loop swap(Loop next) {
        requireTheMemoryOfTheServer();
        return WorldPartition.swap(next);
    }

    // A crowd fills the heap: with another collector or a heap that grows, its pauses are what is measured.
    private static void requireTheMemoryOfTheServer() {
        final MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        final boolean isZgc = ManagementFactory.getGarbageCollectorMXBeans().stream()
                .anyMatch(collector -> collector.getName().startsWith("ZGC"));
        if (!isZgc || (heap.getInit() != heap.getMax())) {
            throw new IllegalStateException("Run it with -XX:+UseZGC, -Xms equal to -Xmx and -XX:+AlwaysPreTouch");
        }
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
                null,
                WorldPartition.inFlightAggregates(),
                loop,
                Duration.ofDays(1),
                Duration.ofDays(1),
                new SimpleMeterRegistry()));
    }
}
