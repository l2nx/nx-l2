/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * @param turn how far the camera turns aside from the object, in degrees
 * @param rise the same upwards
 * @param relativeAngle of unknown meaning, as is the last one
 */
@Builder(toBuilder = true)
public record SSpecialCamera(
        int objectId,
        int distance,
        int yaw,
        int pitch,
        int travelMillis,
        int stayMillis,
        int turn,
        int rise,
        boolean wide,
        int relativeAngle,
        int unknown)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD6);
        out.writeIntLE(objectId);
        out.writeIntLE(distance);
        out.writeIntLE(yaw);
        out.writeIntLE(pitch);
        out.writeIntLE(travelMillis);
        out.writeIntLE(stayMillis);
        out.writeIntLE(turn);
        out.writeIntLE(rise);
        out.writeIntLE(wide ? 1 : 0);
        out.writeIntLE(relativeAngle);
        out.writeIntLE(unknown);
    }
}
