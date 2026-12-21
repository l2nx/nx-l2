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
class BuyListTest {
    private static final int LIST_ID = 1;
    private static final int LIMITED = 1_001;
    private static final int SOLD_OUT = 1_002;
    private static final int UNLIMITED = 1_003;
    // Opcode, sub-opcode, an int and the money, then the list id.
    private static final int HEADER = 1 + 2 + 4 + 8 + 4;
    // Two ids and an int before the count; type, slot, enchant, attributes and price after it.
    private static final int BEFORE_COUNT = 4 + 4;
    private static final int AFTER_COUNT = 56;

    @Nested
    class WriteImpl {
        // Off the loop, as on an IO thread: the counts are those of the moment the list was built.
        @Test
        void writeImpl_shouldWriteTheListedProductsWithTheirCountsWhenBuilt() {
            final Product limited = new Product(LIST_ID, template(LIMITED), 10, 60, 5);
            final Product soldOut = new Product(LIST_ID, template(SOLD_OUT), 10, 60, 5);
            final Product unlimited = new Product(LIST_ID, template(UNLIMITED), 10, -1, -1);

            final BuyList packet = WorldLoopExtension.callInPass(() -> {
                final BuyListHolder holder = new BuyListHolder(LIST_ID);
                holder.addProduct(limited);
                holder.addProduct(soldOut);
                holder.addProduct(unlimited);
                soldOut.setCount(0);
                return new BuyList(holder, 1_000, 0);
            });
            WorldLoopExtension.runInPass(() -> limited.setCount(2));

            final Listing actual = listing(packet);

            assertThat(actual.size()).isEqualTo(actual.entries().size());
            assertThat(actual.entries()).containsExactly(new Entry(LIMITED, 5), new Entry(UNLIMITED, 0));
        }
    }

    private static Listing listing(BuyList packet) {
        final String hex = written(out -> packet.writeImpl(null, new PacketWriter(out)));
        return read(hex, BuyListTest::listing);
    }

    private static Listing listing(ByteBuf in) {
        in.skipBytes(HEADER);
        final int size = in.readShortLE();
        final List<Entry> entries = new ArrayList<>();
        while (in.isReadable()) {
            final int itemId = in.readIntLE();
            in.skipBytes(BEFORE_COUNT);
            entries.add(new Entry(itemId, in.readLongLE()));
            in.skipBytes(AFTER_COUNT);
        }

        return new Listing(size, entries);
    }

    private static ItemTemplate template(int id) {
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.getId()).thenReturn(id);
        when(template.getBodyPart()).thenReturn(BodyPart.NONE);
        return template;
    }

    private record Listing(int size, List<Entry> entries) {}

    private record Entry(int itemId, long count) {}
}
