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

/** The window for taking items out of a warehouse, in two parts. */
public sealed interface SWarehouseWithdrawList extends WirePacket {
    int OPCODE = 0x42;

    int OWN = 1;
    /** Not the number of {@link SWarehouseDepositList}. */
    int CLAN = 2;

    /**
     * @param adena what the player carries
     * @param usedSlots of the player's inventory
     * @param total how many items the page has
     */
    @Builder(toBuilder = true)
    record Header(int warehouse, long adena, int usedSlots, int total) implements SWarehouseWithdrawList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeShortLE(warehouse);
            out.writeLongLE(adena);
            out.writeIntLE(usedSlots);
            out.writeIntLE(total);
        }
    }

    @Builder(toBuilder = true)
    record Page(int usedSlots, List<Item> items) implements SWarehouseWithdrawList {
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.PAGE);
            out.writeZero(2);
            out.writeIntLE(usedSlots);
            out.writeIntLE(items.size());
            for (Item item : items) {
                ItemList.write(out, item);
                out.writeIntLE(item.objectId());
                out.writeZero(2 * Integer.BYTES);
            }
        }
    }
}
