/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param need 0 to create a second password, 1 to enter it, 2 for nothing */
public record SEx2ndPasswordCheck(int need) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x108);
        out.writeIntLE(need);
        out.writeIntLE(0);
    }
}
