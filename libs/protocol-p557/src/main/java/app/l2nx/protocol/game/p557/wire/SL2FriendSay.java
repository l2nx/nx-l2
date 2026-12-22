/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record SL2FriendSay(String receiverName, String senderName, String text) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x78);
        // Meaning unknown.
        out.writeIntLE(0);
        Wire.writeString(out, receiverName);
        Wire.writeString(out, senderName);
        Wire.writeString(out, text);
    }
}
