/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;

/** The items that can go into a mail, in the two parts of {@link SItemlist}. */
public sealed interface SExReplyPostItemList extends WirePacket {
    int EX_OPCODE = 0x0B3;

    record Header(int total) implements SExReplyPostItemList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(0xFE);
            out.writeShortLE(EX_OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeIntLE(total);
        }
    }

    /** @param page of the item list, which has the same body */
    record Page(SItemlist.Page page) implements SExReplyPostItemList {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(0xFE);
            out.writeShortLE(EX_OPCODE);
            ItemList.writePage(out, page);
        }
    }
}
