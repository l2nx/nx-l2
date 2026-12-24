/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SGmViewWarehouseWithdrawList(String ownerName, long adena, List<Item> items) implements WirePacket {
    public SGmViewWarehouseWithdrawList {
        items = List.copyOf(items);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9B);
        Wire.writeString(out, ownerName);
        out.writeLongLE(adena);
        out.writeShortLE(items.size());
        for (Item item : items) {
            ItemList.write(out, item);
            out.writeIntLE(item.objectId());
        }
    }
}
