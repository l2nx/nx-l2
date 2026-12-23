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

/** What a player may send to the chosen character: the head, then the items. No frame of it was recorded. */
public sealed interface SPackageSendableList extends WirePacket {
    int OPCODE = 0xD2;

    /** A guess after {@link SWarehouseWithdrawList.Header}: no description of this page is known. */
    @Builder(toBuilder = true)
    record Header(int receiverId, long adena, int total) implements SPackageSendableList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeIntLE(receiverId);
            out.writeLongLE(adena);
            out.writeIntLE(total);
        }
    }

    record Page(List<Item> items) implements SPackageSendableList {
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
