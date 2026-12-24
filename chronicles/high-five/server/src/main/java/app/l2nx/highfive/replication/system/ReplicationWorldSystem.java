/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.partition.WorldSystem;
import app.l2nx.highfive.replication.AppearanceSender;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateSender;
import io.micrometer.core.instrument.Clock;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

// Public for the scenes that are measured, which play on a loop of their own.
@Component
public class ReplicationWorldSystem implements WorldSystem {
    private final ReplicationProperties properties;
    private final CrowdProperties crowd;
    private final ViewProperties view;
    private final ReplicationMetrics metrics;
    private final Clock clock;
    private final StateSender sender;
    private final AppearanceSender appearances;

    ReplicationWorldSystem(
            ReplicationProperties properties,
            CrowdProperties crowd,
            ViewProperties view,
            MeterRegistry registry,
            StateSender sender,
            AppearanceSender appearances) {
        this.properties = properties;
        this.crowd = crowd;
        this.view = view;
        metrics = new ReplicationMetrics(registry);
        clock = registry.config().clock();
        this.sender = sender;
        this.appearances = appearances;
    }

    @Override
    public void install(Loop loop) {
        final StateReplication replication = new StateReplication(properties, metrics, clock::monotonicTime, sender);
        replication.install(loop);
        new CrowdReplication(crowd, metrics, clock::monotonicTime, appearances).install(loop);
        final ViewFilling filling = new ViewFilling(view, properties.passBudget(), clock::monotonicTime);
        filling.install(loop);
        Replication.bind(replication, filling);
    }
}
