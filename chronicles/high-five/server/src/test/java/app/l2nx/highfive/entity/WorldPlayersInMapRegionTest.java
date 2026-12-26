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
import app.l2nx.highfive.entity.actor.Npc;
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
    private static final int REGION = 912;
    private static final int OTHER_REGION = 913;

    private final MapRegionData regions = mock(MapRegionData.class);
    private final Player player = playerIn(REGION);
    private final Player neighbour = playerIn(REGION);
    private final Player distant = playerIn(OTHER_REGION);

    @Test
    void forEachPlayerInMapRegion_shouldTakeThePlayerAndHisNeighboursOnly() {
        assertThat(playersAround(player)).containsExactly(player, neighbour);
    }

    @Test
    void forEachPlayerInMapRegion_shouldTakeThePlayersAroundAnNpc() {
        final Npc npc = mock(Npc.class);
        when(regions.getMapRegionLocId(npc)).thenReturn(OTHER_REGION);

        assertThat(playersAround(npc)).containsExactly(distant);
    }

    private Player playerIn(int region) {
        final Player created = mock(Player.class);
        when(regions.getMapRegionLocId(created)).thenReturn(region);
        return created;
    }

    private List<Player> playersAround(WorldObject object) {
        final List<Player> reached = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS);
                    MockedStatic<MapRegionData> data = mockStatic(MapRegionData.class)) {
                data.when(MapRegionData::getInstance).thenReturn(regions);
                world.when(World::getPlayers).thenReturn(List.of(player, distant, neighbour));

                World.forEachPlayerInMapRegion(object, reached::add);
            }
        });
        return reached;
    }
}
