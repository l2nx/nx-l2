/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Asks for the items that can go into a mail. */
public record CExRequestPostItemList() implements WirePacket {
    public static final int EX_OPCODE = 0x62;

    public static final CExRequestPostItemList INSTANCE = new CExRequestPostItemList();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
    }
}
