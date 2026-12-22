/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CExSetPledgePowerGrade(String name, int rank) implements WirePacket {
    public static final int EX_OPCODE = 0x15;

    public static CExSetPledgePowerGrade decode(ByteBuf body) {
        return Bodies.parse(
                "CExSetPledgePowerGrade", body, in -> new CExSetPledgePowerGrade(Wire.readString(in), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        Wire.writeString(out, name);
        out.writeIntLE(rank);
    }
}
