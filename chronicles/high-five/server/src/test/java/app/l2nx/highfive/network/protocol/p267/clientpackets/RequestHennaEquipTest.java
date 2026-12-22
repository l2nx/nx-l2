/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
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
class RequestHennaEquipTest {
    private static final int SYMBOL_ID = 1;
    private static final int DYE_ID = 20_000_053;
    private static final int WEAR_COUNT = 10;
    private static final int WEAR_FEE = 100;

    private final HeldItems items = new HeldItems();
    private final EtcItem dyes = items.template(DYE_ID, "is_stackable", true);
    private final EtcItem adena = items.template(Inventory.ADENA_ID, "is_stackable", true);
    private final Player player = items.player(80, 20, 1_000);
    private final PlayerInventory inventory = player.getInventory();
    private final GameClient client = mock(GameClient.class);
    private final Henna henna = mock(Henna.class);
    private final Hennas hennas = mock(Hennas.class);
    private MockedStatic<HennaData> hennaData;
    private MockedStatic<Hennas> slice;

    @BeforeEach
    void setUp() {
        when(player.getAdena()).thenCallRealMethod();
        when(hennas.freeSlots(player)).thenReturn(1);
        slice = mockStatic(Hennas.class);
        slice.when(Hennas::getInstance).thenReturn(hennas);
        when(player.isGM()).thenReturn(true);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        when(henna.getDyeItemId()).thenReturn(DYE_ID);
        when(henna.getWearCount()).thenReturn(WEAR_COUNT);
        when(henna.getWearFee()).thenReturn(WEAR_FEE);
        when(henna.isAllowedClass(any())).thenReturn(true);
        final HennaData data = mock(HennaData.class);
        when(data.getHenna(SYMBOL_ID)).thenReturn(henna);
        hennaData = mockStatic(HennaData.class);
        hennaData.when(HennaData::getInstance).thenReturn(data);
    }

    @AfterEach
    void tearDown() {
        hennaData.close();
        slice.close();
        WorldLoopExtension.runInPass(items::forgetTheItems);
        items.close();
    }

    @Nested
    class Equip {
        @Test
        void equip_shouldTakeTheDyesAndTheFeeAndDrawTheSymbol_whenBothAreFree() {
            WorldLoopExtension.runInPass(() -> {
                held(dyes, WEAR_COUNT);
                held(adena, WEAR_FEE);
                equip();
            });

            assertThat(left(dyes)).isZero();
            assertThat(left(adena)).isZero();
            verify(hennas).draw(player, henna);
        }

        @ParameterizedTest(name = "adena pending={0}")
        @ValueSource(booleans = {false, true})
        void equip_shouldTakeNothing_whenAMailInFlightReservedTheDyesOrTheAdena(boolean adenaPending) {
            WorldLoopExtension.runInPass(() -> {
                final Item dyeStack = held(dyes, WEAR_COUNT);
                final Item adenaStack = held(adena, WEAR_FEE);
                final IntList handle = IntList.of((adenaPending ? adenaStack : dyeStack).getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    equip();
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }
            });

            assertThat(left(dyes)).isEqualTo(WEAR_COUNT);
            assertThat(left(adena)).isEqualTo(WEAR_FEE);
            verify(hennas, never()).draw(any(), any());
        }
    }

    private Item held(EtcItem template, long count) {
        return items.hold(inventory, template, count);
    }

    private long left(EtcItem template) {
        return WorldLoopExtension.callInPass(() -> inventory.getInventoryItemCount(template.getId(), -1));
    }

    private void equip() {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(SYMBOL_ID);
        final RequestHennaEquip packet = new RequestHennaEquip();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
