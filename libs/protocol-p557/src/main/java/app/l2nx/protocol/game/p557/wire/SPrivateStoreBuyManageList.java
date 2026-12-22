/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The window in which the owner says what the store buys: first the list of the last store, then what may be asked for. */
public sealed interface SPrivateStoreBuyManageList extends WirePacket {
    int OPCODE = 0xBD;

    /** @param offered how many items the page has */
    @Builder(toBuilder = true)
    record Header(int ownerId, long adena, List<StoreItem> asked, int offered) implements SPrivateStoreBuyManageList {
        public Header {
            asked = List.copyOf(asked);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeIntLE(ownerId);
            out.writeLongLE(adena);
            out.writeIntLE(asked.size());
            for (StoreItem item : asked) {
                item.write(out);
                out.writeLongLE(item.item().count());
            }
            out.writeIntLE(offered);
        }
    }

    record Page(List<OfferedItem> items) implements SPrivateStoreBuyManageList {
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public void write(ByteBuf out) {
            SPrivateStoreManageList.writePage(out, OPCODE, items);
        }
    }
}
