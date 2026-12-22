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

/** The window of an exchange opens: first the other player, then what the viewer may offer. */
public sealed interface STradeStart extends WirePacket {
    int OPCODE = 0x14;

    /** @param level of the other player */
    @Builder(toBuilder = true)
    record Header(int objectId, int level, boolean friend, boolean clanMate, boolean ally) implements STradeStart {
        private static final int FRIEND = 1;
        private static final int CLAN_MATE = 1 << 1;
        private static final int ALLY = 1 << 3;

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeIntLE(objectId);
            out.writeByte((friend ? FRIEND : 0) | (clanMate ? CLAN_MATE : 0) | (ally ? ALLY : 0));
            out.writeByte(level);
        }
    }

    record Page(List<Item> items) implements STradeStart {
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            ItemList.writePage(out, new SItemlist.Page(items.size(), items));
        }
    }
}
