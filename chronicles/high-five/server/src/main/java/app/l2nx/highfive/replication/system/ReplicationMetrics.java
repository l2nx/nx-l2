/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;

public final class ReplicationMetrics {
    private final Timer wait;
    private final DistributionSummary waiting;

    public ReplicationMetrics(MeterRegistry registry) {
        waiting = DistributionSummary.builder("l2nx.replication.waiting")
                .description("Creatures left waiting for their interval or for the budget of the next pass")
                .register(registry);
        wait = Timer.builder("l2nx.replication.wait")
                .description("Longest wait of a change sent in a pass")
                .register(registry);
    }

    void waiting(int creatures) {
        waiting.record(creatures);
    }

    void sent(long longestWaitMillis) {
        wait.record(longestWaitMillis, TimeUnit.MILLISECONDS);
    }
}
