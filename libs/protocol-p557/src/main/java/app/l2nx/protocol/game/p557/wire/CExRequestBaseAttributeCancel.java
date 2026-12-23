/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Takes one attribute off an item. */
public record CExRequestBaseAttributeCancel(int objectId, int attribute) implements WirePacket {
    public static final int EX_OPCODE = 0x23;

    public static CExRequestBaseAttributeCancel decode(ByteBuf body) {
        return Bodies.parse(
                "CExRequestBaseAttributeCancel",
                body,
                in -> new CExRequestBaseAttributeCancel(in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(objectId);
        out.writeIntLE(attribute);
    }
}
