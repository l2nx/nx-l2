/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;

/** The quest items, in the two parts of {@link SItemlist} under an opcode of their own. */
public sealed interface SExQuestItemList extends WirePacket {
    int EX_OPCODE = 0x0CA;

    record Header(int total) implements SExQuestItemList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(0xFE);
            out.writeShortLE(EX_OPCODE);
            out.writeByte(SItemlist.HEADER);
            // Blocked items, of which no recorded frame has any.
            out.writeZero(2);
            out.writeIntLE(total);
        }
    }

    /** @param page of the item list, which has the same body */
    record Page(SItemlist.Page page) implements SExQuestItemList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(0xFE);
            out.writeShortLE(EX_OPCODE);
            ItemList.writePage(out, page);
        }
    }
}
