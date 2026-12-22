/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Opens the box of received mails. */
public record CExRequestReceivedPostList() implements WirePacket {
    public static final int EX_OPCODE = 0x64;

    public static final CExRequestReceivedPostList INSTANCE = new CExRequestReceivedPostList();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
    }
}
