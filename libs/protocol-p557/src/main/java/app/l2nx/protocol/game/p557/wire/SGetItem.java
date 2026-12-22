/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Somebody bends down for an item on the ground. */
@Builder(toBuilder = true)
public record SGetItem(int takerId, int objectId, int x, int y, int z) implements WirePacket {
    public static SGetItem read(ByteBuf body) {
        return Bodies.parse(
                "SGetItem",
                body,
                in -> builder()
                        .takerId(in.readIntLE())
                        .objectId(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x17);
        out.writeIntLE(takerId);
        out.writeIntLE(objectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
