/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import app.l2nx.engine.core.loop.Durations;
import java.time.Duration;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What a client is shown of a player that very many clients see.
 *
 * @param nearViewers so many of the nearest viewers see a player whole; with no more viewers than that, all do. More
 *     than there are players online switches the rules for crowds off
 * @param nearRefresh longest time until they are chosen again
 */
@Builder(toBuilder = true)
@ConfigurationProperties("l2nx.replication.crowd")
public record CrowdProperties(
        @DefaultValue("400") int nearViewers,
        @DefaultValue("2s") Duration nearRefresh) {
    public CrowdProperties {
        if (nearViewers < 1) {
            throw new IllegalArgumentException(
                    "l2nx.replication.crowd.near-viewers must be at least 1, but is " + nearViewers);
        }
        Durations.requireWholeMillis("l2nx.replication.crowd.near-refresh", nearRefresh);
    }
}
