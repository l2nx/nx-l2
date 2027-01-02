/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;

/** The bag of another player as a game master sees it: a header and a page, as the own one. No real client confirms it. */
public sealed interface SGmViewItemlist extends WirePacket {
    int OPCODE = 0x9A;

    record Header(String ownerName, int limit, int total) implements SGmViewItemlist {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            Wire.writeString(out, ownerName);
            out.writeIntLE(limit);
            // Not known.
            out.writeZero(2);
            out.writeIntLE(total);
        }
    }

    /** @param page of the item list, which has the same body */
    record Page(SItemlist.Page page) implements SGmViewItemlist {
        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            ItemList.writePage(out, page);
        }
    }
}
