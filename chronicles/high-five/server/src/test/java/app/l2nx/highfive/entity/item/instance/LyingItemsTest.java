/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.instance;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LyingItemsTest {
    private static final UUID CHARACTER = new UUID(0, 1);
    private static final UUID ANOTHER = new UUID(0, 2);
    private static final WorldRegion REGION = new WorldRegion(1, 1, 1);
    private static final LyingItems.Place HERE = new LyingItems.Place(REGION, 0);

    @Test
    void counts_shouldFollowWhoLaidAThingDown_untilItIsGone() {
        final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
            LyingItems.forgetAll();
            LyingItems.add(CHARACTER, HERE);
            LyingItems.add(CHARACTER, HERE);
            LyingItems.add(ANOTHER, HERE);
            LyingItems.add(null, HERE);
            LyingItems.remove(CHARACTER, HERE);
            LyingItems.remove(ANOTHER, HERE);
            final List<Integer> counts = List.of(
                    LyingItems.of(CHARACTER),
                    LyingItems.of(ANOTHER),
                    LyingItems.ofPlayers(),
                    LyingItems.ofMonsters(),
                    LyingItems.at(REGION, 0),
                    LyingItems.at(REGION, 7),
                    LyingItems.at(null, 0));
            LyingItems.forgetAll();
            return counts;
        });

        assertThat(actual).containsExactly(1, 0, 1, 1, 1, 0, 0);
    }
}
