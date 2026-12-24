/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param itemId the calculator that was used */
public record SShowCalc(int itemId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xE2);
        out.writeIntLE(itemId);
    }
}
