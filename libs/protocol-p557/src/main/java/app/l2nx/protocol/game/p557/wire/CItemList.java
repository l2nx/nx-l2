/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** Asks for the inventory. */
public record CItemList() implements WirePacket {
    public static final int OPCODE = 0x14;

    public static final CItemList INSTANCE = new CItemList();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
    }
}
