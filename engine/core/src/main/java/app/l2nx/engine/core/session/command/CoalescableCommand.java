/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.session.command;

import org.jspecify.annotations.Nullable;

/**
 * An intent of which a run that waits together runs as one command: by default as its last one, since only the latest
 * counts.
 */
public interface CoalescableCommand extends Command {
    /**
     * Asked of a command whose predecessor of the same type still waits. Whoever keeps something of its predecessors
     * bounds how much: a client may send any number of them.
     *
     * @return the command that runs for both, {@code null} when each has to run
     */
    default @Nullable CoalescableCommand mergedWith(CoalescableCommand earlier) {
        return this;
    }
}
