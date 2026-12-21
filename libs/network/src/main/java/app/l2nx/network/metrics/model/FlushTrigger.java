/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.metrics.model;

public enum FlushTrigger {
    /** Within the connection's flush rate, at once or in its next slot. */
    PACED("paced"),
    /** Before a close. */
    IMMEDIATE("immediate"),
    FULL("full");

    private final String tag;

    FlushTrigger(String tag) {
        this.tag = tag;
    }

    public String tag() {
        return tag;
    }
}
