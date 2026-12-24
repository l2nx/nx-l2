/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SExBrNotifyGamePoint(int objectId, long points) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0D9);
        out.writeIntLE(objectId);
        out.writeLongLE(points);
        out.writeIntLE(0);
    }
}
