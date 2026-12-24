/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SGmViewItemlist(String ownerName, int limit, List<Item> items) implements WirePacket {
    public SGmViewItemlist {
        items = List.copyOf(items);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9A);
        Wire.writeString(out, ownerName);
        out.writeIntLE(limit);
        out.writeShortLE(1);
        out.writeShortLE(items.size());
        items.forEach(item -> ItemList.write(out, item));
    }
}
