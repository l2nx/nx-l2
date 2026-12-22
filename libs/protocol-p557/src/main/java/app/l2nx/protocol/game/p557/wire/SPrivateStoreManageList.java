/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** The window in which the owner puts items on sale: first the list of the last store, then what is not in it. */
public sealed interface SPrivateStoreManageList extends WirePacket {
    int OPCODE = 0xA0;

    /** @param offered how many items the page has */
    @Builder(toBuilder = true)
    record Header(int ownerId, boolean soldAsAWhole, long adena, List<StoreItem> onSale, int offered)
            implements SPrivateStoreManageList {
        public Header {
            onSale = List.copyOf(onSale);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(SItemlist.HEADER);
            out.writeIntLE(ownerId);
            out.writeIntLE(soldAsAWhole ? 1 : 0);
            out.writeLongLE(adena);
            out.writeIntLE(onSale.size());
            onSale.forEach(item -> item.write(out));
            out.writeIntLE(offered);
        }
    }

    record Page(List<OfferedItem> items) implements SPrivateStoreManageList {
        public Page {
            items = List.copyOf(items);
        }

        @Override
        public void write(ByteBuf out) {
            writePage(out, OPCODE, items);
        }
    }

    static void writePage(ByteBuf out, int opcode, List<OfferedItem> items) {
        out.writeByte(opcode);
        out.writeByte(SItemlist.PAGE);
        out.writeIntLE(items.size());
        out.writeIntLE(items.size());
        for (OfferedItem offered : items) {
            ItemList.write(out, offered.item());
            out.writeLongLE(offered.referencePrice());
        }
    }
}
