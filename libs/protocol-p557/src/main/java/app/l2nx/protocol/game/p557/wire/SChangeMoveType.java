/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SChangeMoveType(int objectId, boolean running) implements WirePacket {
    public static SChangeMoveType read(ByteBuf body) {
        return Bodies.parse("SChangeMoveType", body, in -> {
            final SChangeMoveType packet = new SChangeMoveType(in.readIntLE(), in.readIntLE() == 1);
            in.skipBytes(4);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x28);
        out.writeIntLE(objectId);
        out.writeIntLE(running ? 1 : 0);
        out.writeIntLE(0);
    }
}
