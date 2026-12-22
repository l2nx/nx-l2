/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestExEnchantItemAttributeTest {
    private final Player player = WorldTestObjects.player(1);
    private final GameClient client = mock(GameClient.class);

    @Test
    void run_shouldEndTheExchangeAndUseNoStone_whileAnExchangeIsOpen() {
        when(client.getPlayer()).thenReturn(player);
        final Item stone = mock(Item.class);
        when(stone.getObjectId()).thenReturn(7);

        final boolean windowOpen = WorldLoopExtension.callInPass(() -> {
            EnchantWindows.openWithStone(player, stone);
            try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class)) {
                exchanges.when(() -> Exchanges.isBusy(player)).thenReturn(true);
                run(8);
                exchanges.verify(() -> Exchanges.cancel(player));
            }
            return EnchantWindows.isAnyOpen(player);
        });

        assertThat(windowOpen).isFalse();
        verify(player, never()).getInventory();
    }

    private void run(int item) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(item);
        final RequestExEnchantItemAttribute packet = new RequestExEnchantItemAttribute();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
