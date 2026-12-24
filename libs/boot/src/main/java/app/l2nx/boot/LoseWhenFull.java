/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.boot;

import java.util.concurrent.atomic.LongAdder;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.async.AsyncQueueFullPolicy;
import org.apache.logging.log4j.core.async.EventRoute;

/**
 * Whoever logs never waits for a slot of the ring, named in {@code log4j2.component.properties}. Log4j's own
 * {@code Discard} lets events above its threshold wait, and prints its warning on the thread that logs.
 */
public final class LoseWhenFull implements AsyncQueueFullPolicy {
    private static final LongAdder LOST = new LongAdder();

    static long lost() {
        return LOST.sum();
    }

    @Override
    public EventRoute getRoute(long backgroundThreadId, Level level) {
        LOST.increment();
        return EventRoute.DISCARD;
    }
}
