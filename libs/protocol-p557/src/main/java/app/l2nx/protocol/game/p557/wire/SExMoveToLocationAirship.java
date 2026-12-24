/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SExMoveToLocationAirship(int objectId, int targetX, int targetY, int targetZ, int x, int y, int z)
        implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x066);
        out.writeIntLE(objectId);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
