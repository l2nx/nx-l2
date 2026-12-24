/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param result 1 for a purchase, -1 without the points, -2 for no such product, -4 without room, -9 in a wrong state */
public record SExBrBuyProductAck(int result) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0DC);
        out.writeIntLE(result);
    }
}
