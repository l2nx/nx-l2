/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** Another player asks to become a friend. */
public record SFriendAddRequest(String inviterName) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x83);
        // Meaning unknown.
        out.writeByte(0);
        Wire.writeString(out, inviterName);
    }
}
