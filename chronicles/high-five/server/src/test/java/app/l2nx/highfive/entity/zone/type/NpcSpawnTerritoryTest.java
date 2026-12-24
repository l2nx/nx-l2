/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcSpawnTerritoryTest {
    private static NpcSpawnTerritory territory() {
        return new NpcSpawnTerritory("territory", new ZoneCuboid(0, 1000, 0, 1000, -100, 100));
    }

    private static ZoneCuboid westernHalf() {
        return new ZoneCuboid(0, 500, 0, 1000, -100, 100);
    }

    @Nested
    class BannedTerritories {
        @Test
        void isInsideZone_shouldExcludeABannedPart() {
            final NpcSpawnTerritory territory = territory();

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                territory.addBannedTerritory(westernHalf());
                return List.of(territory.isInsideZone(250, 500), territory.isInsideZone(750, 500));
            });

            assertThat(actual).containsExactly(false, true);
        }
    }
}
