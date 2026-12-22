/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldPlayersInMapRegionTest {
    @Test
    void forEachPlayerInMapRegion_shouldTakeThePlayerAndHisNeighboursOnly() {
        final Player player = mock(Player.class);
        final Player neighbour = mock(Player.class);
        final Player distant = mock(Player.class);
        final MapRegionData regions = mock(MapRegionData.class);
        when(regions.getMapRegionLocId(player)).thenReturn(912);
        when(regions.getMapRegionLocId(neighbour)).thenReturn(912);
        when(regions.getMapRegionLocId(distant)).thenReturn(913);
        final List<Player> reached = new ArrayList<>();

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS);
                    MockedStatic<MapRegionData> data = mockStatic(MapRegionData.class)) {
                data.when(MapRegionData::getInstance).thenReturn(regions);
                world.when(World::getPlayers).thenReturn(List.of(player, distant, neighbour));

                World.forEachPlayerInMapRegion(player, reached::add);
            }
        });

        assertThat(reached).containsExactly(player, neighbour);
    }
}
