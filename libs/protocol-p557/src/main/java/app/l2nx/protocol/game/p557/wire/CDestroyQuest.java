/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CDestroyQuest(int questId) implements WirePacket {
    public static final int OPCODE = 0x63;

    public static CDestroyQuest decode(ByteBuf body) {
        return Bodies.parse("CDestroyQuest", body, in -> new CDestroyQuest(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(questId);
    }
}
