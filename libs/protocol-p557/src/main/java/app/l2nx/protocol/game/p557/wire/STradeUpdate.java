/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** What is left of an item in the list of what the viewer may offer, in two parts. */
public sealed interface STradeUpdate extends WirePacket {
    int OPCODE = 0x81;

    record Header() implements STradeUpdate {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeIntLE(1);
        }
    }

    /**
     * @param item its count is what is left
     * @param gone the item leaves the list
     */
    @Builder(toBuilder = true)
    record Page(Item item, boolean gone) implements STradeUpdate {
        private static final int CHANGED = 3;
        private static final int REMOVED = 2;

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.PAGE);
            out.writeIntLE(1);
            out.writeIntLE(1);
            out.writeShortLE(gone ? REMOVED : CHANGED);
            ItemList.write(out, item);
        }
    }
}
