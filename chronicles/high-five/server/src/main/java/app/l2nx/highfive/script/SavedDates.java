/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Instant;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Runs code of a script once, on a date that outlives a restart, such as the return of a raid boss. A date that has come
 * is no longer stored.
 */
@Component
@SingleWriter
@RequiredArgsConstructor
public class SavedDates {
    private final ScriptGuard guard;
    // Each date is a constant of its script.
    private final Map<ServerValue, ScheduledFuture<?>> waiting = new IdentityHashMap<>();

    /** Stores the date and runs the code when it comes. The code of an earlier call for this date no longer runs. */
    public void runAt(ServerValue date, Instant instant, Runnable code) {
        WorldPartition.assertOwner();
        date.set(instant.toEpochMilli());
        await(date, code);
    }

    /**
     * For the start of the server: the code runs when the stored date comes, soon when it has passed.
     *
     * @return {@code false} when nothing is awaited: no date was set, or its code has run
     */
    public boolean resume(ServerValue date, Runnable code) {
        WorldPartition.assertOwner();
        if (date.get() == 0) {
            return false;
        }
        await(date, code);
        return true;
    }

    private void await(ServerValue date, Runnable code) {
        final ScheduledFuture<?> earlier = waiting.remove(date);
        if (earlier != null) {
            earlier.cancel(false);
        }
        final long delay = Math.max(0, date.get() - ClockBridge.wallMillis());
        waiting.put(date, WorldPartition.loop().schedule(() -> run(date, code), delay, TimeUnit.MILLISECONDS));
    }

    private void run(ServerValue date, Runnable code) {
        waiting.remove(date);
        date.set(0);
        guard.run(code.getClass().getNestHost().getSimpleName(), "saved date", code);
    }
}
