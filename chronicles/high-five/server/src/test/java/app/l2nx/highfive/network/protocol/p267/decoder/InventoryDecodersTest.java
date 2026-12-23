/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.inventory.command.ArrangeInventory;
import app.l2nx.highfive.inventory.command.ArrangeInventory.Place;
import app.l2nx.highfive.inventory.command.ShowLinkedItem;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class InventoryDecodersTest {
    @Test
    void arrange_shouldReadEveryPlace() {
        assertThat(InventoryDecoders.arrange(ints(2, 7, 0, 8, 3), null))
                .isEqualTo(new ArrangeInventory(List.of(new Place(7, 0), new Place(8, 3))));
    }

    @Test
    void arrange_shouldFail_whenTheCountExceedsTheBody() {
        assertThatThrownBy(() -> InventoryDecoders.arrange(ints(Integer.MAX_VALUE, 7, 0), null))
                .isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void linkedItem_shouldNameTheItem() {
        assertThat(InventoryDecoders.linkedItem(ints(7), null)).isEqualTo(new ShowLinkedItem(7));
    }

    private static ByteBuf ints(int... values) {
        final ByteBuf frame = Unpooled.buffer();
        for (int value : values) {
            frame.writeIntLE(value);
        }
        return frame;
    }
}
