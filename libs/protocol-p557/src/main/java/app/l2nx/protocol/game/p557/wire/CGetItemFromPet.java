/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record CGetItemFromPet(int objectId, long count) implements WirePacket {
    public static final int OPCODE = 0x2C;

    public static CGetItemFromPet decode(ByteBuf body) {
        return Bodies.parse("CGetItemFromPet", body, in -> new CGetItemFromPet(in.readIntLE(), in.readLongLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(objectId);
        out.writeLongLE(count);
        // Of unknown meaning, not read.
        out.writeIntLE(0);
    }
}
