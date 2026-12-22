/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Durations;
import app.l2nx.highfive.replication.Receivers;
import java.time.Duration;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param interval shortest time between two sends of what one creature shows to a few: HP, own state, effect icons
 * @param appearanceInterval the same for what every viewer sees, the largest packet
 * @param passBudget sends of one pass may take this long together; the rest waits for the next pass
 */
@Builder(toBuilder = true)
@ConfigurationProperties("l2nx.replication")
public record ReplicationProperties(
        @DefaultValue("50ms") Duration interval,
        @DefaultValue("100ms") Duration appearanceInterval,
        @DefaultValue("10ms") Duration passBudget) {
    public ReplicationProperties {
        Durations.requireWholeMillis("l2nx.replication.interval", interval);
        Durations.requireWholeMillis("l2nx.replication.appearance-interval", appearanceInterval);
        Durations.requireWholeMillis("l2nx.replication.pass-budget", passBudget);
    }

    Duration interval(Receivers receivers) {
        return switch (receivers) {
            case FEW, RELATIONS -> interval;
            case VIEWERS -> appearanceInterval;
        };
    }
}
