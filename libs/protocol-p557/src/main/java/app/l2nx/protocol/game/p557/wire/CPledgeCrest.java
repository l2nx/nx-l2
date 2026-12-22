/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CPledgeCrest(int clanId, int crestId) implements WirePacket {
    public static final int OPCODE = 0x67;

    public static CPledgeCrest decode(ByteBuf body) {
        return Bodies.parse("CPledgeCrest", body, in -> new CPledgeCrest(in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(clanId);
        out.writeIntLE(crestId);
    }
}
