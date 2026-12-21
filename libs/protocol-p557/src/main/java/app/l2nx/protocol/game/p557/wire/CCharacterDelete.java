/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CCharacterDelete(int slot) implements WirePacket {
    public static final int OPCODE = 0x0D;

    public static CCharacterDelete decode(ByteBuf body) {
        return new CCharacterDelete(Bodies.parse("CCharacterDelete", body, ByteBuf::readIntLE));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(slot);
    }
}
