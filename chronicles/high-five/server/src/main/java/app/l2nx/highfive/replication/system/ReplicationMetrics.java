/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.highfive.replication.ReplicationLane;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class ReplicationMetrics {
    private static final String LANE = "lane";

    private final Map<ReplicationLane, Timer> wait = new EnumMap<>(ReplicationLane.class);
    private final Map<ReplicationLane, DistributionSummary> waiting = new EnumMap<>(ReplicationLane.class);

    public ReplicationMetrics(MeterRegistry registry) {
        for (ReplicationLane lane : ReplicationLane.values()) {
            final String tag = lane.name().toLowerCase(Locale.ROOT);
            waiting.put(
                    lane,
                    DistributionSummary.builder("l2nx.replication.waiting")
                            .description("Creatures left waiting for their interval or for the budget of the next pass")
                            .tag(LANE, tag)
                            .register(registry));
            wait.put(
                    lane,
                    Timer.builder("l2nx.replication.wait")
                            .description("Longest wait of a change sent in a pass")
                            .tag(LANE, tag)
                            .register(registry));
        }
    }

    void waiting(ReplicationLane lane, int creatures) {
        waiting.get(lane).record(creatures);
    }

    void sent(ReplicationLane lane, long longestWaitMillis) {
        wait.get(lane).record(longestWaitMillis, TimeUnit.MILLISECONDS);
    }
}
