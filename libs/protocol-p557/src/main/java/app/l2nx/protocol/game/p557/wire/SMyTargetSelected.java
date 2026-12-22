/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param color the level difference that colours the name, 0 for a target a click does not attack */
@Builder(toBuilder = true)
public record SMyTargetSelected(int objectId, int color) implements WirePacket {
    private static final int SELECTED = 1;

    public static SMyTargetSelected read(ByteBuf body) {
        return Bodies.parse("SMyTargetSelected", body, in -> {
            in.skipBytes(4);
            final SMyTargetSelected packet = new SMyTargetSelected(in.readIntLE(), in.readShortLE());
            in.skipBytes(4 + 1);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xB9);
        out.writeIntLE(SELECTED);
        out.writeIntLE(objectId);
        out.writeShortLE(color);
        out.writeIntLE(0);
        out.writeByte(0);
    }
}
