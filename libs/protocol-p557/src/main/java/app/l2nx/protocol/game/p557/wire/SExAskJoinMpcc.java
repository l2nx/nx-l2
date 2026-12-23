/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** The leader of a command channel invites. No real client confirms it. */
public record SExAskJoinMpcc(String inviterName) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x1A);
        Wire.writeString(out, inviterName);
        out.writeIntLE(0); // Meaning unknown.
    }
}
