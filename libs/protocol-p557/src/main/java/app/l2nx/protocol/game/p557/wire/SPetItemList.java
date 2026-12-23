/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import java.util.List;

public record SPetItemList(List<Item> items) implements WirePacket {
    public static final int OPCODE = 0xB3;

    public SPetItemList {
        items = List.copyOf(items);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeShortLE(items.size());
        for (Item item : items) {
            ItemList.write(out, item);
        }
    }
}
