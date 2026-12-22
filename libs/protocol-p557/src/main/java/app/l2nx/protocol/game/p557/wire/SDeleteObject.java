/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record SDeleteObject(int objectId) implements WirePacket {
    public static SDeleteObject read(ByteBuf body) {
        return Bodies.parse("SDeleteObject", body, in -> {
            final SDeleteObject packet = new SDeleteObject(in.readIntLE());
            in.skipBytes(1);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x08);
        out.writeIntLE(objectId);
        out.writeByte(0);
    }
}
