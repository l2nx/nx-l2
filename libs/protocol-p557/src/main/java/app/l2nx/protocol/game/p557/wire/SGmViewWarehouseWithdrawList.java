/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** The warehouse of another player as a game master sees it: a header and a page. No real client confirms it. */
public sealed interface SGmViewWarehouseWithdrawList extends WirePacket {
    int OPCODE = 0x9B;

    record Header(String ownerName, long adena, int total) implements SGmViewWarehouseWithdrawList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            Wire.writeString(out, ownerName);
            out.writeLongLE(adena);
            out.writeIntLE(total);
        }
    }

    record Page(List<Item> items) implements SGmViewWarehouseWithdrawList {
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.PAGE);
            out.writeIntLE(items.size());
            out.writeIntLE(items.size());
            for (Item item : items) {
                ItemList.write(out, item);
                out.writeIntLE(item.objectId());
            }
        }
    }
}
