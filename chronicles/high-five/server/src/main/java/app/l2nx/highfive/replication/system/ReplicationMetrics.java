/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.highfive.replication.ReplicationLane;
import io.micrometer.core.instrument.Counter;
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
    private final DistributionSummary crowdPlayers;
    private final Counter choicesOfTheSame;
    private final DistributionSummary changedByChoice;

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
        crowdPlayers = DistributionSummary.builder("l2nx.replication.crowd.players")
                .description("Players shown whole to their nearest viewers only, counted at each look for crowds")
                .register(registry);
        choicesOfTheSame = Counter.builder("l2nx.replication.crowd.same")
                .description("Choices of the nearest viewers of a player that changed nobody")
                .register(registry);
        changedByChoice = DistributionSummary.builder("l2nx.replication.crowd.changed")
                .description(
                        "Viewers that began or ceased to see a player whole by one choice, without the choices that"
                                + " changed nobody")
                .register(registry);
    }

    void waiting(ReplicationLane lane, int creatures) {
        waiting.get(lane).record(creatures);
    }

    void crowdPlayers(int players) {
        crowdPlayers.record(players);
    }

    void chosen(int changed) {
        if (changed == 0) {
            choicesOfTheSame.increment();
        } else {
            changedByChoice.record(changed);
        }
    }

    void sent(ReplicationLane lane, long longestWaitMillis) {
        wait.get(lane).record(longestWaitMillis, TimeUnit.MILLISECONDS);
    }
}
