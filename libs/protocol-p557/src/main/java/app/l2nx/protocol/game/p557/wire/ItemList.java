/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** Items of l2-protocol inside packets it has no record for: an item writes itself only within its own item list. */
final class ItemList {
    private static final int OPCODE_BYTES = 1;
    // The opcode, the part, the total and the count of the page.
    private static final int HEAD_BYTES = 2 * OPCODE_BYTES + 2 * Integer.BYTES;

    private ItemList() {}

    /** The page as the item list has it, without the opcode. */
    static void writePage(ByteBuf out, SItemlist.Page page) {
        writeWithout(OPCODE_BYTES, page, out);
    }

    /** The item alone. */
    static void write(ByteBuf out, Item item) {
        writeWithout(HEAD_BYTES, new SItemlist.Page(1, List.of(item)), out);
    }

    private static void writeWithout(int headBytes, SItemlist.Page page, ByteBuf out) {
        final ByteBuf list = out.alloc().buffer();
        try {
            page.write(list);
            out.writeBytes(list.skipBytes(headBytes));
        } finally {
            list.release();
        }
    }
}
