/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** A skill is pressed. */
public record CMagicSkillUse(int skillId, boolean ctrlPressed, boolean shiftPressed) implements WirePacket {
    public static final int OPCODE = 0x39;

    public static CMagicSkillUse decode(ByteBuf body) {
        return Bodies.parse(
                "CMagicSkillUse",
                body,
                in -> new CMagicSkillUse(in.readIntLE(), in.readIntLE() != 0, in.readByte() != 0));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(skillId);
        out.writeIntLE(ctrlPressed ? 1 : 0);
        out.writeByte(shiftPressed ? 1 : 0);
    }
}
