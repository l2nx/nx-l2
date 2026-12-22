/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/**
 * @param action 0 blocks, 1 unblocks, 2 asks for the list, 3 refuses all messages, 4 takes them again
 * @param name {@code null} when the action needs none
 */
public record CBlockPacket(int action, String name) implements WirePacket {
    public static final int OPCODE = 0xA9;

    public static CBlockPacket decode(ByteBuf body) {
        return Bodies.parse("CBlockPacket", body, in -> {
            final int action = in.readIntLE();
            return new CBlockPacket(action, hasName(action) ? Wire.readString(in) : null);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(action);
        if (hasName(action)) {
            Wire.writeString(out, name);
        }
    }

    private static boolean hasName(int action) {
        return (action == 0) || (action == 1);
    }
}
