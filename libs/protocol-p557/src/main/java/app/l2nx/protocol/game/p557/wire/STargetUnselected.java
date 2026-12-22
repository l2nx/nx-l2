/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param objectId who has no target any more */
@Builder(toBuilder = true)
public record STargetUnselected(int objectId, int x, int y, int z) implements WirePacket {
    public static STargetUnselected read(ByteBuf body) {
        return Bodies.parse("STargetUnselected", body, in -> {
            final STargetUnselected packet = builder()
                    .objectId(in.readIntLE())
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
        out.writeByte(0x24);
        out.writeIntLE(objectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(0);
    }
}
