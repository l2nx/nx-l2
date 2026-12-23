/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;

/** An item linked in the chat. The layout is that of a reference server, no client has confirmed it. */
public record SExRpItemLink(Item item) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x06D);
        // Whether the owner is known, the owner and a colour of the line.
        out.writeZero(1 + 2 * Integer.BYTES);
        ItemList.write(out, item);
    }
}
