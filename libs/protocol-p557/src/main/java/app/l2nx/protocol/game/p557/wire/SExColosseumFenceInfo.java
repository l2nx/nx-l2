/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param state 0 hidden, 1 posts only, 2 closed */
@Builder(toBuilder = true)
public record SExColosseumFenceInfo(int objectId, int state, int x, int y, int z, int width, int length)
        implements WirePacket {
    public static SExColosseumFenceInfo read(ByteBuf body) {
        return Bodies.parse(
                "SExColosseumFenceInfo",
                body,
                in -> builder()
                        .objectId(in.readIntLE())
                        .state(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .width(in.readIntLE())
                        .length(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x03);
        out.writeIntLE(objectId);
        out.writeIntLE(state);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(width);
        out.writeIntLE(length);
    }
}
