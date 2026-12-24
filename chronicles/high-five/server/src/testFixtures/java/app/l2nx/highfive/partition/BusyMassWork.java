/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import java.time.Duration;

/** Another crowd has taken the share of the running interval: every piece of the test waits. */
public final class BusyMassWork implements AutoCloseable {
    /** Then those that wait have their turn, after the timers that were asked for before them. */
    public static final Duration UNTIL_THE_END = MassWork.INTERVAL;

    private final MassWork previous;
    private long nanos;

    public BusyMassWork() {
        previous = MassWork.swap(new MassWork(() -> nanos));
        WorldLoopExtension.runInPass(() -> MassWork.run(
                MassWork.Kind.CROWD, () -> nanos += Duration.ofSeconds(1).toNanos()));
    }

    /** The turn of all that wait. */
    public void end() {
        WorldLoopExtension.passAfter(UNTIL_THE_END);
    }

    @Override
    public void close() {
        MassWork.swap(previous);
    }
}
