/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Drops an item on the ground. */
@Builder(toBuilder = true)
public record CDropItem(int objectId, long count, int x, int y, int z) implements WirePacket {
    public static final int OPCODE = 0x17;

    public static CDropItem decode(ByteBuf body) {
        return Bodies.parse(
                "CDropItem",
                body,
                in -> builder()
                        .objectId(in.readIntLE())
                        .count(in.readLongLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(objectId);
        out.writeLongLE(count);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
