/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The place is one on the deck, from the middle of the airship. */
@Builder(toBuilder = true)
public record SExMoveToLocationInAirship(
        int objectId, int airshipId, int targetX, int targetY, int targetZ, int heading) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x06E);
        out.writeIntLE(objectId);
        out.writeIntLE(airshipId);
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
        out.writeIntLE(heading);
    }
}
