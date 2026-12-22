/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** A creature is thrown, rushes or jumps. */
@Builder(toBuilder = true)
public record SFlyToLocation(int objectId, int x, int y, int z, int fromX, int fromY, int fromZ, int type)
        implements WirePacket {
    public static SFlyToLocation read(ByteBuf body) {
        return Bodies.parse("SFlyToLocation", body, in -> {
            final SFlyToLocation packet = builder()
                    .objectId(in.readIntLE())
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .fromX(in.readIntLE())
                    .fromY(in.readIntLE())
                    .fromZ(in.readIntLE())
                    .type(in.readIntLE())
                    .build();
            in.skipBytes(12);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD4);
        out.writeIntLE(objectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(fromX);
        out.writeIntLE(fromY);
        out.writeIntLE(fromZ);
        out.writeIntLE(type);
        // Speed, delay and speed of the gesture: zero leaves them to the client.
        out.writeZero(12);
    }
}
