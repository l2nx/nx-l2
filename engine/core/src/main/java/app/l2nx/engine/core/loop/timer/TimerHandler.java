/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import app.l2nx.engine.core.loop.Loop;

@FunctionalInterface
public interface TimerHandler {
    /**
     * {@code false} when the work was called off from another thread, whose cancel has not reached the queue yet. The
     * entry is then dropped unfired and a periodic entry is not armed again.
     */
    default boolean isCurrent(Loop loop, TimerEntry entry) {
        return true;
    }

    void onTimer(Loop loop, TimerEntry entry);
}
