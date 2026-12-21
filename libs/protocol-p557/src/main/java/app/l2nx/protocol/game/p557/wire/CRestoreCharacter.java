/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CRestoreCharacter(int slot) implements WirePacket {
    public static final int OPCODE = 0x7B;

    public static CRestoreCharacter decode(ByteBuf body) {
        return new CRestoreCharacter(Bodies.parse("CRestoreCharacter", body, ByteBuf::readIntLE));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(slot);
    }
}
