/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Asks what one skill costs. The layout is that of the reference server, no frame of it was recorded. */
public record CAcquireSkillInfo(int skillId, int level, int kind) implements WirePacket {
    public static final int OPCODE = 0x73;

    public static CAcquireSkillInfo decode(ByteBuf body) {
        return Bodies.parse(
                "CAcquireSkillInfo", body, in -> new CAcquireSkillInfo(in.readIntLE(), in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(skillId);
        out.writeIntLE(level);
        out.writeIntLE(kind);
    }
}
