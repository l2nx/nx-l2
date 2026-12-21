/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.partition.WorldSystem;
import app.l2nx.highfive.replication.Replication;
import io.micrometer.core.instrument.Clock;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
class ReplicationWorldSystem implements WorldSystem {
    private final ReplicationProperties properties;
    private final ReplicationMetrics metrics;
    private final Clock clock;

    ReplicationWorldSystem(ReplicationProperties properties, MeterRegistry registry) {
        this.properties = properties;
        metrics = new ReplicationMetrics(registry);
        clock = registry.config().clock();
    }

    @Override
    public void install(Loop loop) {
        final StateReplication replication = new StateReplication(properties, metrics, clock::monotonicTime);
        replication.install(loop);
        Replication.bind(replication);
    }
}
