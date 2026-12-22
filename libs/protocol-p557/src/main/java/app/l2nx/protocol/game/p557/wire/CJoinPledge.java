/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CJoinPledge(int targetId, int pledgeType) implements WirePacket {
    public static final int OPCODE = 0x26;

    public static CJoinPledge decode(ByteBuf body) {
        return Bodies.parse("CJoinPledge", body, in -> new CJoinPledge(in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(targetId);
        out.writeIntLE(pledgeType);
    }
}
