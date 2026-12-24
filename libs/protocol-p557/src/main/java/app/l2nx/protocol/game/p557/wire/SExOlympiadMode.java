/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** @param mode 0 outside of the Olympiad, 2 in a match, 3 to watch one */
public record SExOlympiadMode(int mode) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x07D);
        out.writeByte(mode);
    }
}
