/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** The owner of a room invites. No real client confirms it. */
public record SExAskJoinPartyRoom(String inviterName, String title) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x35);
        Wire.writeString(out, inviterName);
        Wire.writeString(out, title);
    }
}
