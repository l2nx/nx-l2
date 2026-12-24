/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * An item has the layout it has in every other list of this client.
 *
 * @param next {@code null} when no auction follows yet
 */
@Builder(toBuilder = true)
public record SExItemAuctionInfo(boolean opened, int auctioneerId, long price, int secondsLeft, Item item, Next next)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x069);
        out.writeByte(opened ? 1 : 0);
        out.writeIntLE(auctioneerId);
        out.writeLongLE(price);
        out.writeIntLE(secondsLeft);
        ItemList.write(out, item);
        if (next != null) {
            out.writeLongLE(next.price());
            out.writeIntLE(next.start());
            ItemList.write(out, next.item());
        }
    }

    /** @param start in seconds */
    public record Next(long price, int start, Item item) {}
}
