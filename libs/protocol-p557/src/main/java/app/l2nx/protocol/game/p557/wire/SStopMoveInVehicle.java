/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The place is one on the deck, from the middle of the vehicle. */
@Builder(toBuilder = true)
public record SStopMoveInVehicle(int objectId, int vehicleId, int x, int y, int z, int heading) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x7F);
        out.writeIntLE(objectId);
        out.writeIntLE(vehicleId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(heading);
    }
}
