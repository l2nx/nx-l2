/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** A sound that comes from nowhere in particular. */
public record SPlaySound(int kind, String file) implements WirePacket {
    public static final int EFFECT = 0;
    public static final int MUSIC = 1;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9E);
        out.writeIntLE(kind);
        Wire.writeString(out, file);
        // Whether an object makes it, the object and its place.
        out.writeZero(5 * 4);
    }
}
