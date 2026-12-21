/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Returns to the character list. */
public record CExCharacterBack() implements WirePacket {
    public static final int EX_OPCODE = 0x33;

    public static final CExCharacterBack INSTANCE = new CExCharacterBack();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
    }
}
