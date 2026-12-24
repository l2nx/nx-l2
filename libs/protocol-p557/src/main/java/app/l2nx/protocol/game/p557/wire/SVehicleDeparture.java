/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SVehicleDeparture(int objectId, int speed, int rotationSpeed, int targetX, int targetY, int targetZ)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x6C);
        out.writeIntLE(objectId);
        out.writeIntLE(speed);
        out.writeIntLE(rotationSpeed);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
    }
}
