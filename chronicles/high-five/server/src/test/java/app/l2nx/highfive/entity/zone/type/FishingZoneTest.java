/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FishingZoneTest {
    @Nested
    class SetParameter {
        @Test
        void setParameter_shouldMarkTheHotSprings() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final FishingZone zone = new FishingZone(1);
                zone.setParameter("hot_springs", "true");
                return zone.isHotSprings();
            });

            assertThat(actual).isTrue();
        }
    }
}
