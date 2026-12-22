/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record COustPledgeMember(String name) implements WirePacket {
    public static final int OPCODE = 0x29;

    public static COustPledgeMember decode(ByteBuf body) {
        return Bodies.parse("COustPledgeMember", body, in -> new COustPledgeMember(Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        Wire.writeString(out, name);
    }
}
