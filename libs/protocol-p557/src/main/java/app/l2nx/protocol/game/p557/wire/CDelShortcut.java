/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param position counted over all pages of 12 */
public record CDelShortcut(int position) implements WirePacket {
    public static final int OPCODE = 0x3F;

    public static CDelShortcut decode(ByteBuf body) {
        return Bodies.parse("CDelShortcut", body, in -> new CDelShortcut(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(position);
    }
}
