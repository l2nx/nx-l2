/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RequestSetCropTest {
    private static final int MANOR_ID = 3;
    private static final int CROP_ID = 5073;

    private final Player player = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private MockedStatic<CastleManorManager> manors;
    private MockedStatic<Talks> talks;
    private int maxItemsInPacket;

    @BeforeEach
    void lordFacesTheChamberlain() {
        final Clan clan = mock(Clan.class);
        when(clan.getCastleId()).thenReturn(MANOR_ID);
        when(player.getClan()).thenReturn(clan);
        when(player.hasAccess(ClanAccess.CASTLE_MANOR)).thenReturn(true);
        final Npc chamberlain = mock(Npc.class);
        when(chamberlain.canInteract(player)).thenReturn(true);
        talks = mockStatic(Talks.class);
        talks.when(() -> Talks.npcOf(player)).thenReturn(chamberlain);
        when(client.getPlayer()).thenReturn(player);

        when(manor.isModifiablePeriod()).thenReturn(true);
        manors = mockStatic(CastleManorManager.class);
        manors.when(CastleManorManager::getInstance).thenReturn(manor);

        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        manors.close();
        talks.close();
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Run {
        @Test
        void run_shouldAnswerActionFailed_whenTheManorRefusesThePlan() {
            when(manor.setNextCropProcure(any(), eq(MANOR_ID))).thenReturn(false);

            WorldLoopExtension.runInPass(() -> send(5));

            verify(manor).setNextCropProcure(any(), eq(MANOR_ID));
            verify(player).sendPacket(ActionFailed.STATIC_PACKET);
        }

        @Test
        void run_shouldAnswerActionFailed_whenTheChamberlainIsGone() {
            talks.when(() -> Talks.npcOf(player)).thenReturn(null);

            WorldLoopExtension.runInPass(() -> send(5));

            verify(manor, never()).setNextCropProcure(any(), eq(MANOR_ID));
            verify(player).sendPacket(ActionFailed.STATIC_PACKET);
        }

        @Test
        void run_shouldAnswerActionFailed_whenAnAmountIsNegative() {
            WorldLoopExtension.runInPass(() -> send(-1));

            verify(manor, never()).setNextCropProcure(any(), eq(MANOR_ID));
            verify(player).sendPacket(ActionFailed.STATIC_PACKET);
        }

        @Test
        void run_shouldStoreAnEmptyPlan_whenEveryAmountIsZero() {
            when(manor.setNextCropProcure(List.of(), MANOR_ID)).thenReturn(true);

            WorldLoopExtension.runInPass(() -> send(0));

            verify(manor).setNextCropProcure(List.of(), MANOR_ID);
            verify(player, never()).sendPacket(ActionFailed.STATIC_PACKET);
        }
    }

    private void send(long amount) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(MANOR_ID)
                .writeIntLE(1)
                .writeIntLE(CROP_ID)
                .writeLongLE(amount)
                .writeLongLE(50)
                .writeByte(1);
        final RequestSetCrop packet = new RequestSetCrop();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
