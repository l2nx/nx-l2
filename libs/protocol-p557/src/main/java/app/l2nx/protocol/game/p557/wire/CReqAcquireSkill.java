/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * Learns a skill. The layout is that of the reference server, no frame of it was recorded.
 *
 * @param subunit the unit of the clan, which only a squad skill names, else 0
 */
@Builder(toBuilder = true)
public record CReqAcquireSkill(int skillId, int level, int subLevel, int kind, int subunit) implements WirePacket {
    public static final int OPCODE = 0x7C;
    public static final int SQUAD_KIND = 3;

    public static CReqAcquireSkill decode(ByteBuf body) {
        return Bodies.parse("CReqAcquireSkill", body, in -> {
            final int skillId = in.readIntLE();
            final int level = in.readUnsignedShortLE();
            final int subLevel = in.readUnsignedShortLE();
            final int kind = in.readIntLE();
            return CReqAcquireSkill.builder()
                    .skillId(skillId)
                    .level(level)
                    .subLevel(subLevel)
                    .kind(kind)
                    .subunit(kind == SQUAD_KIND ? in.readIntLE() : 0)
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(skillId);
        out.writeShortLE(level);
        out.writeShortLE(subLevel);
        out.writeIntLE(kind);
        if (kind == SQUAD_KIND) {
            out.writeIntLE(subunit);
        }
    }
}
