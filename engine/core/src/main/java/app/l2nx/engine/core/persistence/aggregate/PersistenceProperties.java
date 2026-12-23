/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import app.l2nx.engine.core.loop.Durations;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param writeBehindInterval the window of each aggregate: a crash loses at most this much of its progress */
@ConfigurationProperties("l2nx.persistence")
public record PersistenceProperties(
        @DefaultValue("30s") Duration writeBehindInterval,
        @DefaultValue("60s") Duration lastSavesStallTimeout,
        @DefaultValue("140s") Duration lastSavesTimeout) {
    public PersistenceProperties {
        Durations.requireWholeMillis("l2nx.persistence.write-behind-interval", writeBehindInterval);
    }
}
