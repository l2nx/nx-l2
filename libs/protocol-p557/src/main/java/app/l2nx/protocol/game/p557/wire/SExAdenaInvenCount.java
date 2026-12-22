/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param usedSlots without quest items */
@Builder(toBuilder = true)
public record SExAdenaInvenCount(long adena, int usedSlots) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x141);
        out.writeLongLE(adena);
        out.writeShortLE(usedSlots);
    }
}
