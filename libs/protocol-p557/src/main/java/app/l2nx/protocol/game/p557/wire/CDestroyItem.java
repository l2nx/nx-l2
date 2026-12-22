/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record CDestroyItem(int objectId, long count) implements WirePacket {
    public static final int OPCODE = 0x60;

    public static CDestroyItem decode(ByteBuf body) {
        return Bodies.parse("CDestroyItem", body, in -> new CDestroyItem(in.readIntLE(), in.readLongLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(objectId);
        out.writeLongLE(count);
    }
}
