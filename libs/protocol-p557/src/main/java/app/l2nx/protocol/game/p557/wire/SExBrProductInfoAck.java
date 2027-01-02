/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** A product of the item mall, and what the player can pay with. No real client confirms it. */
@Builder(toBuilder = true)
public record SExBrProductInfoAck(int id, int price, BrItem item, long adena, long points) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0DB);
        out.writeIntLE(id);
        out.writeIntLE(price);
        out.writeIntLE(1);
        item.write(out);
        out.writeLongLE(adena);
        out.writeLongLE(points);
        // Coins of heroes.
        out.writeZero(8);
    }
}
