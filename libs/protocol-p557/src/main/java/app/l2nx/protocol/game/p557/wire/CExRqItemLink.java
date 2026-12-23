/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param unknown a byte High Five has not */
public record CExRqItemLink(int objectId, int unknown) implements WirePacket {
    public static final int EX_OPCODE = 0x01E;

    public static CExRqItemLink decode(ByteBuf body) {
        return Bodies.parse("CExRqItemLink", body, in -> new CExRqItemLink(in.readIntLE(), in.readUnsignedByte()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(objectId);
        out.writeByte(unknown);
    }
}
