/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** A party has joined the command channel or left it. No real client confirms it. */
public record SExMpccPartyInfoUpdate(ChannelParty party, boolean joined) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x5C);
        party.write(out);
        out.writeIntLE(joined ? 1 : 0);
    }
}
