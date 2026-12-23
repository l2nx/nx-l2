/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;

/** The whole command channel. No real client confirms it. */
public record SExMultiPartyCommandChannelInfo(String leaderName, int members, List<ChannelParty> parties)
        implements WirePacket {
    public SExMultiPartyCommandChannelInfo {
        parties = List.copyOf(parties);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x31);
        Wire.writeString(out, leaderName);
        out.writeIntLE(0); // Whether the loot goes to the channel.
        out.writeIntLE(members);
        out.writeIntLE(parties.size());
        parties.forEach(party -> party.write(out));
    }
}
