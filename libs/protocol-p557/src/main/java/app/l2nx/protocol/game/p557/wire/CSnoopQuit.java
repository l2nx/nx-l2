/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CSnoopQuit(int snoopedId) implements WirePacket {
    public static final int OPCODE = 0xB4;

    public static CSnoopQuit decode(ByteBuf body) {
        return new CSnoopQuit(Bodies.parse("CSnoopQuit", body, ByteBuf::readIntLE));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(snoopedId);
    }
}
