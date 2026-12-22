/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("CommunityBoardConfig")
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class BoardShopPacketsTest {
    private final boolean board = CommunityBoardConfig.CUSTOM_CB_ENABLED;
    private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;

    @BeforeEach
    void switchTheBoardOff() {
        CommunityBoardConfig.CUSTOM_CB_ENABLED = false;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void restore() {
        CommunityBoardConfig.CUSTOM_CB_ENABLED = board;
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    /** A packet and how many ints one of its items takes: a frame of another length is refused before the list. */
    static Stream<Arguments> deals() {
        return Stream.of(
                Arguments.of(Named.of("buy", new RequestBuyItem()), 3),
                Arguments.of(Named.of("sell", new RequestSellItem()), 4),
                Arguments.of(Named.of("refund", new RequestRefundItem()), 1));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deals")
    void run_shouldRefuseTheListOfTheBoard_whenTheServerHasNoBoardShop(ClientPacket packet, int itemInts) {
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.hasRefund()).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        final BuyListData lists = mock(BuyListData.class);
        final ByteBuf frame =
                Unpooled.buffer().writeIntLE(BoardAccess.SHOP_LIST).writeIntLE(1);
        for (int i = 0; i < itemInts; i++) {
            frame.writeIntLE(1);
        }

        try (MockedStatic<BuyListData> data = mockStatic(BuyListData.class)) {
            data.when(BuyListData::getInstance).thenReturn(lists);
            packet.decode(client, frame);
            WorldLoopExtension.runInPass(packet::run);
        } finally {
            frame.release();
        }

        verify(player).sendPacket(ActionFailed.STATIC_PACKET);
        verify(lists, never()).getBuyList(BoardAccess.SHOP_LIST);
    }
}
