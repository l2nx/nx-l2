/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CFriendAddRequest(String name) implements WirePacket {
    public static final int OPCODE = 0x77;

    public static CFriendAddRequest decode(ByteBuf body) {
        return Bodies.parse("CFriendAddRequest", body, in -> new CFriendAddRequest(Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, name);
    }
}
