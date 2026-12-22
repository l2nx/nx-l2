/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CExSetAcademyMaster(int set, String memberName, String otherName) implements WirePacket {
    public static final int EX_OPCODE = 0x12;

    public static CExSetAcademyMaster decode(ByteBuf body) {
        return Bodies.parse(
                "CExSetAcademyMaster",
                body,
                in -> new CExSetAcademyMaster(in.readIntLE(), Wire.readString(in), Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(set);
        Wire.writeString(out, memberName);
        Wire.writeString(out, otherName);
    }
}
