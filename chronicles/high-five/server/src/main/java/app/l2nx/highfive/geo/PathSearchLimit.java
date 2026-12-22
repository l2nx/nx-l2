/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.geo;

import app.l2nx.highfive.clock.GameTimeBucket;
import io.github.bucket4j.Bucket;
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
        return GameTimeBucket.of(BURST, PER_SECOND, Duration.ofSeconds(1));
    }
}
