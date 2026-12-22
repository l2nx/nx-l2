/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * @param objectId what the sound comes from, 0 for nothing in particular
 * @param x where it is heard from, with y and z
 */
@Builder(toBuilder = true)
public record SPlaySound(int kind, String file, int objectId, int x, int y, int z) implements WirePacket {
    public static final int EFFECT = 0;
    public static final int MUSIC = 1;
    public static final int VOICE = 2;

    /** A sound that comes from nowhere in particular. */
    public static SPlaySound of(int kind, String file) {
        return builder().kind(kind).file(file).build();
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x9E);
        out.writeIntLE(kind);
        Wire.writeString(out, file);
        out.writeIntLE(objectId == 0 ? 0 : 1);
        out.writeIntLE(objectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
