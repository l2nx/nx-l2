/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestRestartPointTest {
    /** The match counts who is still alive, so a fallen fighter must not rise before it has done so. */
    @ParameterizedTest(name = "in a match of the Olympiad: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldTakeTheDeadToTown_unlessTheyFightInTheOlympiad(boolean inMatch) {
        final Player player = mock(Player.class);
        when(player.isDead()).thenReturn(true);
        when(player.canRevive()).thenReturn(true);
        when(player.isInOlympiadMode()).thenReturn(inMatch);
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        final MapRegionData regions = mock(MapRegionData.class);
        when(regions.getTeleToLocation(any(), any())).thenReturn(new Location(1, 2, 3));
        final RequestRestartPoint packet = new RequestRestartPoint();
        final ByteBuf frame = Unpooled.buffer().writeIntLE(0);
        packet.decode(client, frame);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<MapRegionData> data = mockStatic(MapRegionData.class);
                    MockedStatic<CastleManager> castles = mockStatic(CastleManager.class)) {
                data.when(MapRegionData::getInstance).thenReturn(regions);
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                packet.run();
            }
        });

        verify(player, times(inMatch ? 0 : 1)).teleToLocation(any(Location.class), anyBoolean());
    }

    /** The respawn of an attacker waits, and a healer may be faster. */
    @ParameterizedTest(name = "still dead: {0}")
    @ValueSource(booleans = {true, false})
    void deathTask_shouldTakeThePlayerToTown_onlyWhenStillDead(boolean dead) {
        final Player player = mock(Player.class);
        when(player.isDead()).thenReturn(dead);
        final MapRegionData regions = mock(MapRegionData.class);
        when(regions.getTeleToLocation(any(), any())).thenReturn(new Location(1, 2, 3));

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<MapRegionData> data = mockStatic(MapRegionData.class)) {
                data.when(MapRegionData::getInstance).thenReturn(regions);
                new RequestRestartPoint().new DeathTask(player).run();
            }
        });

        verify(player, times(dead ? 1 : 0)).teleToLocation(any(Location.class), anyBoolean());
    }
}
