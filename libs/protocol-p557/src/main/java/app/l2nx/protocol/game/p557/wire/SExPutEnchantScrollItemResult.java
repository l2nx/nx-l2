/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param scrollObjectId 0 for a refusal */
public record SExPutEnchantScrollItemResult(int scrollObjectId) implements WirePacket {
    public static final int EX_OPCODE = 0x155;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(scrollObjectId);
    }
}
