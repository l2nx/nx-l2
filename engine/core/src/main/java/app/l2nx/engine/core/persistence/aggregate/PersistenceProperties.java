/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import app.l2nx.engine.core.loop.Durations;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * How what happens in the game gets into the database.
 *
 * @param writeBehindInterval the window of each aggregate: a crash loses at most this much of its progress
 * @param linkedShare how long the loop works on linked saves before it goes on with the game; with zero it takes one
 *     aggregate at a time
 * @param lastSavesStallTimeout at a stop: the server gives up when no save has succeeded for so long
 * @param lastSavesTimeout at a stop: the server gives up after so long in all
 */
@ConfigurationProperties("l2nx.persistence")
public record PersistenceProperties(
        @DefaultValue("30s") Duration writeBehindInterval,
        @DefaultValue("5ms") Duration linkedShare,
        @DefaultValue("60s") Duration lastSavesStallTimeout,
        @DefaultValue("140s") Duration lastSavesTimeout) {
    public PersistenceProperties {
        Durations.requireWholeMillis("l2nx.persistence.write-behind-interval", writeBehindInterval);
        if (linkedShare.isNegative()) {
            throw new IllegalArgumentException(
                    "l2nx.persistence.linked-share (%s) must not be negative".formatted(linkedShare));
        }
        Durations.requireWholeMillis("l2nx.persistence.last-saves-stall-timeout", lastSavesStallTimeout);
        Durations.requireWholeMillis("l2nx.persistence.last-saves-timeout", lastSavesTimeout);
        if (lastSavesStallTimeout.compareTo(lastSavesTimeout) > 0) {
            throw new IllegalArgumentException(
                    "l2nx.persistence.last-saves-stall-timeout (%s) must not be longer than l2nx.persistence.last-saves-timeout (%s)"
                            .formatted(lastSavesStallTimeout, lastSavesTimeout));
        }
    }
}
