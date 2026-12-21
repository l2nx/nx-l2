/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.highfive.replication.Receivers;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class ReplicationMetrics {
    private static final String RECEIVERS = "receivers";

    private final Map<Receivers, Timer> wait = new EnumMap<>(Receivers.class);
    private final Map<Receivers, DistributionSummary> waiting = new EnumMap<>(Receivers.class);

    public ReplicationMetrics(MeterRegistry registry) {
        for (Receivers receivers : Receivers.values()) {
            final String tag = receivers.name().toLowerCase(Locale.ROOT);
            waiting.put(
                    receivers,
                    DistributionSummary.builder("l2nx.replication.waiting")
                            .description("Creatures left waiting for their interval or for the budget of the next pass")
                            .tag(RECEIVERS, tag)
                            .register(registry));
            wait.put(
                    receivers,
                    Timer.builder("l2nx.replication.wait")
                            .description("Longest wait of a change sent in a pass")
                            .tag(RECEIVERS, tag)
                            .register(registry));
        }
    }

    void waiting(Receivers receivers, int creatures) {
        waiting.get(receivers).record(creatures);
    }

    void sent(Receivers receivers, long longestWaitMillis) {
        wait.get(receivers).record(longestWaitMillis, TimeUnit.MILLISECONDS);
    }
}
