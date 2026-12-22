/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(ClockBridgeExtension.LOCK)
class AnswerTradeRequestTest {
    private static final int REQUESTER = 268_435_610;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final Player requester = mock(Player.class, CALLS_REAL_METHODS);
    private final GameClient client = mock(GameClient.class);

    @Test
    void run_shouldStartNoTradeAndLeaveTheRequest_whenItWasForSomethingElse() {
        final AccessLevel access = mock(AccessLevel.class);
        when(access.allowTransaction()).thenReturn(true);
        doReturn(access).when(player).getAccessLevel();
        doReturn(true).when(player).startTrade(any());
        doNothing().when(player).sendPacket(any(ServerPacket.class));
        doNothing().when(player).sendPacket(any(SystemMessageId.class));
        doReturn(REQUESTER).when(requester).getObjectId();
        when(client.getPlayer()).thenReturn(player);

        final Player stillAsking = WorldLoopExtension.callInPass(() -> {
            World.addObject(requester);
            try {
                requester.setOnlineStatus(true, false);
                requester.onTransactionRequest(player, RequestKind.FRIEND);
                accept();
                return player.getActiveRequester(RequestKind.FRIEND);
            } finally {
                World.removeObject(requester);
            }
        });

        verify(player, never()).startTrade(any());
        assertThat(stillAsking).isSameAs(requester);
    }

    private void accept() {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(1);
        final AnswerTradeRequest packet = new AnswerTradeRequest();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
