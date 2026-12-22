/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Another player selected a target. */
@Builder(toBuilder = true)
public record STargetSelected(int objectId, int targetObjectId, int x, int y, int z) implements WirePacket {
    public static STargetSelected read(ByteBuf body) {
        return Bodies.parse("STargetSelected", body, in -> {
            final STargetSelected packet = builder()
                    .objectId(in.readIntLE())
                    .targetObjectId(in.readIntLE())
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .build();
            in.skipBytes(4);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x23);
        out.writeIntLE(objectId);
        out.writeIntLE(targetObjectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(0);
    }
}
