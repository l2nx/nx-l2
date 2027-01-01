/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import static org.mockito.Mockito.mock;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.gracia.repository.GraciaSeedRepository;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

/** For the tests of what depends on a seed of Gracia. */
public final class GraciaSeedsFixture {
    private GraciaSeedsFixture() {}

    /** From here on both seeds are at their first stage. */
    public static void startAnew() {
        new GraciaSeeds(mock(GraciaSeedRepository.class), mock(JdbcAggregateOperations.class));
    }

    /** The Seed of Infinity has begun this stage just now, so it is open at the third one. Nobody is told. */
    public static void infinityIsAt(int stage) {
        isAt(GraciaSeed.INFINITY, stage);
    }

    /** The Seed of Destruction has begun this stage just now, so it is open at the second one. Nobody is told. */
    public static void destructionIsAt(int stage) {
        isAt(GraciaSeed.DESTRUCTION, stage);
    }

    private static void isAt(GraciaSeed seed, int stage) {
        startAnew();
        WorldLoopExtension.runInPass(() -> GraciaSeeds.set(
                seed,
                SeedState.FIRST.toBuilder()
                        .stage(stage)
                        .stageBeganAt(ClockBridge.wallMillis())
                        .build()));
    }
}
