/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param reason {@link #FREE}, or a reason of {@link SCharacterCreateFail} */
public record SExCheckCharName(int reason) implements WirePacket {
    public static final int FREE = -1;

    public static SExCheckCharName read(ByteBuf body) {
        return new SExCheckCharName(Bodies.parse("SExCheckCharName", body, ByteBuf::readIntLE));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x10E);
        out.writeIntLE(reason);
    }
}
