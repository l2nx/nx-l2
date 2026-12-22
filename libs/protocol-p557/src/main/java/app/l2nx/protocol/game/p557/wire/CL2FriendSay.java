/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CL2FriendSay(String text, String receiverName) implements WirePacket {
    public static final int OPCODE = 0x6B;

    public static CL2FriendSay decode(ByteBuf body) {
        return Bodies.parse("CL2FriendSay", body, in -> new CL2FriendSay(Wire.readString(in), Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, text);
        Wire.writeString(out, receiverName);
    }
}
