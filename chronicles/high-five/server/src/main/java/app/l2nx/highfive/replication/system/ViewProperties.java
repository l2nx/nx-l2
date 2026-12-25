/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * How fast clients are shown a crowd that is new to them.
 *
 * @param fillRate bytes in a second for all clients together; raise it on a line faster than one gigabit
 * @param unsentLimit a client that has not taken so much of what it was sent is passed over; more than
 *     {@code l2nx.network.outbound-limit} closes it
 */
@Builder(toBuilder = true)
@ConfigurationProperties("l2nx.replication.view")
public record ViewProperties(
        @DefaultValue("36MB") DataSize fillRate,
        @DefaultValue("512KB") DataSize unsentLimit) {
    public ViewProperties {
        requirePositive("fill-rate", fillRate);
        requirePositive("unsent-limit", unsentLimit);
    }

    private static void requirePositive(String name, DataSize size) {
        if (size.toBytes() < 1) {
            throw new IllegalArgumentException("l2nx.replication.view." + name + " must be positive, but is " + size);
        }
    }
}
