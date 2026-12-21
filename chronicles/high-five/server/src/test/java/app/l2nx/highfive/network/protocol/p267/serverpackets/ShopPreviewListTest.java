/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static app.l2nx.protocol.codec.test.GoldenBytes.read;
import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.network.codec.PacketWriter;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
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
class ShopPreviewListTest {
    private static final int LIST_ID = 1;
    private static final int WEARABLE = 1_001;
    private static final int ABOVE_EXPERTISE = 1_002;
    private static final int NOT_EQUIPABLE = 1_003;
    // Opcode, four unknown bytes and the money, then the list id.
    private static final int HEADER = 1 + 4 + 8 + 4;
    // Type, slot and the wear price behind the id.
    private static final int AFTER_ID = 2 + 2 + 8;

    @Nested
    class WriteImpl {
        // Off the loop, as on an IO thread.
        @Test
        void writeImpl_shouldListTheEquipableItemsWithinTheExpertise() {
            final List<ItemTemplate> templates = List.of(
                    template(WEARABLE, CrystalType.D, true),
                    template(ABOVE_EXPERTISE, CrystalType.C, true),
                    template(NOT_EQUIPABLE, CrystalType.NONE, false));

            final ShopPreviewList packet = WorldLoopExtension.callInPass(() -> {
                final BuyListHolder holder = new BuyListHolder(LIST_ID);
                templates.forEach(template -> holder.addProduct(new Product(LIST_ID, template, 10, -1, -1)));
                return new ShopPreviewList(holder, 1_000, CrystalType.D.getLevel());
            });
            final String hex = written(out -> packet.writeImpl(null, new PacketWriter(out)));

            assertThat(read(hex, ShopPreviewListTest::itemIds)).containsExactly(WEARABLE);
        }
    }

    private static List<Integer> itemIds(ByteBuf in) {
        in.skipBytes(HEADER);
        final int size = in.readShortLE();
        final List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            ids.add(in.readIntLE());
            in.skipBytes(AFTER_ID);
        }

        assertThat(in.isReadable()).as("nothing behind the listed items").isFalse();
        return ids;
    }

    private static ItemTemplate template(int id, CrystalType grade, boolean equipable) {
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.getId()).thenReturn(id);
        when(template.getCrystalType()).thenReturn(grade);
        when(template.isEquipable()).thenReturn(equipable);
        when(template.getBodyPart()).thenReturn(BodyPart.NONE);
        return template;
    }
}
