/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param subLevel the enchant route and its level, 0 for a skill without an enchant */
public record CExDispel(int objectId, int skillId, int level, int subLevel) implements WirePacket {
    public static final int EX_OPCODE = 0x048;

    public static CExDispel decode(ByteBuf body) {
        return Bodies.parse(
                "CExDispel",
                body,
                in -> new CExDispel(
                        in.readIntLE(), in.readIntLE(), in.readUnsignedShortLE(), in.readUnsignedShortLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(objectId);
        out.writeIntLE(skillId);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
    }
}
