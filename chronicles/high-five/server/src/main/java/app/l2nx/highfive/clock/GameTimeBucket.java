/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clock;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;
import io.github.bucket4j.local.SynchronizationStrategy;
import java.time.Duration;

/** A limit of the world loop: it refills by game time and is not synchronized. */
public final class GameTimeBucket {
    private GameTimeBucket() {}

    public static Bucket of(int burst, int tokens, Duration period) {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(burst).refillGreedy(tokens, period))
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
