/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestSetCastleSiegeTimeTest {
    private static final int CLAN = 268_439_080;
    private static final int OTHER_CLAN = 268_439_081;
    private static final int GIRAN = 3;

    @ParameterizedTest(name = "castle of clan {0}: {1}")
    @CsvSource({CLAN + ", true", OTHER_CLAN + ", false", "0, false"})
    void run_shouldGoOn_onlyForTheLeaderOfTheClanThatOwnsTheCastle(int ownerId, boolean goesOn) {
        final Castle castle = mock(Castle.class);
        when(castle.getOwnerId()).thenReturn(ownerId);
        when(castle.isTimeRegistrationOver()).thenReturn(true);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(GIRAN)).thenReturn(castle);
        final Player leader = mock(Player.class);
        when(leader.getClanId()).thenReturn(CLAN);
        when(leader.isClanLeader()).thenReturn(true);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(leader);
        final ByteBuf frame = Unpooled.buffer().writeIntLE(GIRAN).writeIntLE(1);
        final RequestSetCastleSiegeTime packet = new RequestSetCastleSiegeTime();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        try (MockedStatic<CastleManager> residences = mockStatic(CastleManager.class);
                MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            residences.when(CastleManager::getInstance).thenReturn(castles);
            services.when(() -> NpcServices.admits(eq(leader), any(), any())).thenReturn(true);
            WorldLoopExtension.runInPass(packet::run);
        }

        verify(castle, times(goesOn ? 1 : 0)).isTimeRegistrationOver();
    }
}
