/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The matching rooms of command channels: the game has none. No real client confirms it. */
public record SExListMpccWaiting() implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x9D);
        out.writeIntLE(0);
        out.writeIntLE(0);
    }
}
