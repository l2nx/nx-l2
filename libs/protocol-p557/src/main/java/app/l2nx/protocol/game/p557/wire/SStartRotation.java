/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** The layout is that of a reference server, no client has confirmed it. */
@Builder(toBuilder = true)
public record SStartRotation(int objectId, int heading, int side, int speed) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x7A);
        out.writeIntLE(objectId);
        out.writeIntLE(heading);
        out.writeIntLE(side);
        out.writeIntLE(speed);
    }
}
