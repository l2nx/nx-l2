/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.metrics.model;

public enum RateLimitOutcome {
    /** Reading paused until the bucket refills. */
    THROTTLED("throttled"),
    /** One throttle too many within a minute, or a debt longer than that minute: the connection closed as a flood. */
    CLOSED("closed");

    private final String tag;

    RateLimitOutcome(String tag) {
        this.tag = tag;
    }

    public String tag() {
        return tag;
    }
}
