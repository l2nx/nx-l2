/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record SExRemoveEnchantSupportItemResult() implements WirePacket {
    public static final SExRemoveEnchantSupportItemResult INSTANCE = new SExRemoveEnchantSupportItemResult();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x156);
    }
}
