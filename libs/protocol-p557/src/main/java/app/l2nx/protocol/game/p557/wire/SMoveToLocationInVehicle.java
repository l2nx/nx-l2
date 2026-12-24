/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** Both places are on the deck, from the middle of the vehicle. */
@Builder(toBuilder = true)
public record SMoveToLocationInVehicle(
        int objectId, int vehicleId, int targetX, int targetY, int targetZ, int x, int y, int z) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x7E);
        out.writeIntLE(objectId);
        out.writeIntLE(vehicleId);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
