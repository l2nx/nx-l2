/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** A skill is cast at a point on the ground. */
@Builder(toBuilder = true)
public record CExMagicSkillUseGround(int x, int y, int z, int skillId, boolean ctrlPressed, boolean shiftPressed)
        implements WirePacket {
    public static final int EX_OPCODE = 0x041;

    public static CExMagicSkillUseGround decode(ByteBuf body) {
        return Bodies.parse(
                "CExMagicSkillUseGround",
                body,
                in -> builder()
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .skillId(in.readIntLE())
                        .ctrlPressed(in.readIntLE() != 0)
                        .shiftPressed(in.readByte() != 0)
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(skillId);
        out.writeIntLE(ctrlPressed ? 1 : 0);
        out.writeByte(shiftPressed ? 1 : 0);
    }
}
