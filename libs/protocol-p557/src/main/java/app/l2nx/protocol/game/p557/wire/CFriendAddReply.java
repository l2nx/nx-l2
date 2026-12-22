/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param response 1 accepts */
public record CFriendAddReply(int unknown, int response) implements WirePacket {
    public static final int OPCODE = 0x78;

    public static CFriendAddReply decode(ByteBuf body) {
        return Bodies.parse("CFriendAddReply", body, in -> new CFriendAddReply(in.readUnsignedByte(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeByte(unknown);
        out.writeIntLE(response);
    }
}
