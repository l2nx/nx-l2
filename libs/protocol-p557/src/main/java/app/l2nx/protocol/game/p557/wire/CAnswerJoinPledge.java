/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CAnswerJoinPledge(int answer) implements WirePacket {
    public static final int OPCODE = 0x27;

    public static CAnswerJoinPledge decode(ByteBuf body) {
        return Bodies.parse("CAnswerJoinPledge", body, in -> new CAnswerJoinPledge(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(answer);
    }
}
