/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/**
 * Selects an object without a click on it.
 *
 * @param unknown 1 in nearly every recorded frame, else 0
 */
public record CExTargetActionMenu(int objectId, int unknown) implements WirePacket {
    public static final int EX_OPCODE = 0x100;

    public static CExTargetActionMenu decode(ByteBuf body) {
        return Bodies.parse(
                "CExTargetActionMenu", body, in -> new CExTargetActionMenu(in.readIntLE(), in.readUnsignedShortLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(objectId);
        out.writeShortLE(unknown);
    }
}
