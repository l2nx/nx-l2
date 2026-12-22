/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The window for putting items into a warehouse, in two parts. */
public sealed interface SWarehouseDepositList extends WirePacket {
    int OPCODE = 0x41;

    int OWN = 1;
    int CLAN = 4;

    /**
     * @param adena what the player carries
     * @param total how many items the page has
     */
    @Builder(toBuilder = true)
    record Header(int warehouse, long adena, int total) implements SWarehouseDepositList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeShortLE(warehouse);
            out.writeLongLE(adena);
            out.writeIntLE(0);
            out.writeIntLE(total);
        }
    }

    @Builder(toBuilder = true)
    record Page(int warehouse, List<Item> items) implements SWarehouseDepositList {
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.PAGE);
            out.writeIntLE(warehouse);
            out.writeIntLE(items.size());
            for (Item item : items) {
                ItemList.write(out, item);
                out.writeIntLE(item.objectId());
            }
        }
    }
}
