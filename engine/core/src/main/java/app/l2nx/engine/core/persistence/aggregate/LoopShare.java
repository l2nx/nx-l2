/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import app.l2nx.engine.core.loop.Loop;
import java.time.Duration;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** How long linked saves may work on the loop within an interval, all of them together. */
final class LoopShare {
    /** A quarter of the loop at most while a group of thousands is taken, and still less than a second for it. */
    private static final long INTERVAL_MILLIS = 20;

    private final Loop loop;
    private final long shareNanos;
    private final LongSupplier nanoClock;
    private long intervalUntil = Long.MIN_VALUE;
    private long spentNanos;

    LoopShare(Loop loop, Duration share, LongSupplier nanoClock) {
        this.loop = loop;
        this.shareNanos = share.toNanos();
        this.nanoClock = nanoClock;
    }

    boolean isLeft() {
        renew();
        return spentNanos < shareNanos;
    }

    private void renew() {
        if (loop.gameNow() >= intervalUntil) {
            intervalUntil = loop.gameNow() + INTERVAL_MILLIS;
            spentNanos = 0;
        }
    }

    /** Until there is some again; asked when none {@link #isLeft}. */
    long pauseMillis() {
        return intervalUntil - loop.gameNow();
    }

    <T> T spend(Supplier<T> work) {
        renew();
        final long startedAt = nanoClock.getAsLong();
        try {
            return work.get();
        } finally {
            spentNanos += nanoClock.getAsLong() - startedAt;
        }
    }
}
