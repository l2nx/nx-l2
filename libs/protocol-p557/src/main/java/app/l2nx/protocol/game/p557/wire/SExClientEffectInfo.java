/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param type 0 the state of a zone, 1 the fog, 2 an effect over the picture */
public record SExClientEffectInfo(int type, int key, int value) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0C6);
        out.writeIntLE(type);
        out.writeIntLE(key);
        out.writeIntLE(value);
    }
}
