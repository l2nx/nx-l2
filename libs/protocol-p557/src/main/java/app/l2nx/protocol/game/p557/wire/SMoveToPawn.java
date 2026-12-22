/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param distance at which the client stops before the target */
@Builder(toBuilder = true)
public record SMoveToPawn(
        int objectId, int targetObjectId, int distance, int x, int y, int z, int targetX, int targetY, int targetZ)
        implements WirePacket {
    public static SMoveToPawn read(ByteBuf body) {
        return Bodies.parse(
                "SMoveToPawn",
                body,
                in -> builder()
                        .objectId(in.readIntLE())
                        .targetObjectId(in.readIntLE())
                        .distance(in.readIntLE())
                        .x(in.readIntLE())
                        .y(in.readIntLE())
                        .z(in.readIntLE())
                        .targetX(in.readIntLE())
                        .targetY(in.readIntLE())
                        .targetZ(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x72);
        out.writeIntLE(objectId);
        out.writeIntLE(targetObjectId);
        out.writeIntLE(distance);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
    }
}
