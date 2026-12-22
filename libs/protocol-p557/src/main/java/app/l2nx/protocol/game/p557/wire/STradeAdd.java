/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import app.l2nx.protocol.game.p557.serverpackets.SItemlist;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** An item is put into a half of the exchange window. The client takes it in two parts. */
@Builder(toBuilder = true)
public record STradeAdd(Half half, Part part, Item item) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(half == Half.OWN ? 0x1A : 0x1B);
        out.writeByte(part == Part.HEADER ? SItemlist.HEADER : SItemlist.PAGE);
        if (part == Part.PAGE) {
            out.writeIntLE(1);
        }
        out.writeIntLE(1);
        ItemList.write(out, item);
    }

    public enum Half {
        OWN,
        PARTNER
    }

    /** Both carry the item. */
    public enum Part {
        HEADER,
        PAGE
    }
}
