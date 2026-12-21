/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.transport;

import java.time.Duration;

/** One budget for the steps of a network stop: each step waits only for what is left of it. */
public final class ShutdownDeadline {
    private final long deadlineNanos;

    private ShutdownDeadline(long deadlineNanos) {
        this.deadlineNanos = deadlineNanos;
    }

    public static ShutdownDeadline after(Duration budget) {
        return new ShutdownDeadline(System.nanoTime() + budget.toNanos());
    }

    /** {@link Duration#ZERO} once the deadline has passed. */
    public Duration remaining() {
        return Duration.ofNanos(Math.max(0, deadlineNanos - System.nanoTime()));
    }
}
