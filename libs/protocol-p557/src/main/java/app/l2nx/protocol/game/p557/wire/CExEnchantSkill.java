/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * Asks for the price of a step in the enchant of a skill, or for the step itself: both packets are alike.
 *
 * @param subLevel the enchant, 1,000 a route
 */
@Builder(toBuilder = true)
public record CExEnchantSkill(boolean price, int kind, int skillId, int level, int subLevel) implements WirePacket {
    public static final int EX_OPCODE = 0x0F;
    public static final int PRICE_EX_OPCODE = 0x43;

    public static CExEnchantSkill decode(boolean price, ByteBuf body) {
        return Bodies.parse(
                "CExEnchantSkill",
                body,
                in -> new CExEnchantSkill(
                        price, in.readIntLE(), in.readIntLE(), in.readUnsignedShortLE(), in.readUnsignedShortLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(price ? PRICE_EX_OPCODE : EX_OPCODE);
        out.writeIntLE(kind);
        out.writeIntLE(skillId);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
    }
}
