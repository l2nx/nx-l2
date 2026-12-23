/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Asks what a skill can be enchanted to. */
public record CExEnchantSkillInfo(int skillId, int level, int subLevel) implements WirePacket {
    public static final int EX_OPCODE = 0x0E;

    public static CExEnchantSkillInfo decode(ByteBuf body) {
        return Bodies.parse(
                "CExEnchantSkillInfo",
                body,
                in -> new CExEnchantSkillInfo(in.readIntLE(), in.readUnsignedShortLE(), in.readUnsignedShortLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(skillId);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
    }
}
