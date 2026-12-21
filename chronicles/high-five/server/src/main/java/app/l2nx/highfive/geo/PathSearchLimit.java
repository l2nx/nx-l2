/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.highfive.clock.ClockBridge;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.local.SynchronizationStrategy;
import java.time.Duration;

/**
 * How often one player may make the loop search a path. Above an honest player's clicks: only a click behind an
 * obstacle searches.
 */
public final class PathSearchLimit {
    private static final int BURST = 5;
    private static final int PER_SECOND = 2;

    private PathSearchLimit() {}

    public static Bucket newBucket() {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(BURST).refillGreedy(PER_SECOND, Duration.ofSeconds(1)))
                .withCustomTimePrecision(new GameTimeMeter())
                .withSynchronizationStrategy(SynchronizationStrategy.NONE)
                .build();
    }

    private record GameTimeMeter() implements TimeMeter {
        @Override
        public long currentTimeNanos() {
            return Duration.ofMillis(ClockBridge.gameMillis()).toNanos();
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }
    }
}
