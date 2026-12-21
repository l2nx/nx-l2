/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel.guard;

import io.github.bucket4j.TimeMeter;
import io.netty.util.concurrent.Ticker;

/** The event loop's clock, so a bucket and the loop's scheduled tasks share one time, also under a test's mock. */
record TickerTime(Ticker ticker) implements TimeMeter {
    @Override
    public long currentTimeNanos() {
        return ticker.nanoTime();
    }

    @Override
    public boolean isWallClockBased() {
        return false;
    }
}
