/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param shift whether the click came with Shift */
@Builder(toBuilder = true)
public record CAttack(int objectId, int originX, int originY, int originZ, boolean shift) implements WirePacket {
    public static final int OPCODE = 0x01;

    public static CAttack decode(ByteBuf body) {
        return Bodies.parse(
                "CAttack",
                body,
                in -> new CAttack(in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readIntLE(), in.readByte() != 0));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(objectId);
        out.writeIntLE(originX);
        out.writeIntLE(originY);
        out.writeIntLE(originZ);
        out.writeByte(shift ? 1 : 0);
    }
}
