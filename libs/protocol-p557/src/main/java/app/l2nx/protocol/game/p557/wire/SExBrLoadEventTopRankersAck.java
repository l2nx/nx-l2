/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Always without a row. */
public record SExBrLoadEventTopRankersAck(int eventId, int day) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0C1);
        out.writeIntLE(eventId);
        out.writeIntLE(day);
        // The number of rows, the best score and the own one.
        out.writeZero(3 * Integer.BYTES);
    }
}
