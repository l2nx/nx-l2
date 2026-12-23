/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.clan.view.ClanDetails;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.clan.view.ClanMemberView;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class GMViewPledgeInfo extends ServerPacket {
    private final ClanInspected inspected;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final ClanDetails clan = inspected.window().clan();
        ServerPackets.GM_VIEW_PLEDGE_INFO.writeId(this, buffer);
        buffer.writeString(inspected.playerName());
        buffer.writeInt(clan.handle());
        buffer.writeInt(0);
        buffer.writeString(clan.name());
        buffer.writeString(clan.leaderName());
        buffer.writeInt(clan.crestId());
        buffer.writeInt(clan.level());
        buffer.writeInt(clan.castleId());
        buffer.writeInt(clan.clanHallId());
        buffer.writeInt(clan.fortId());
        buffer.writeInt(clan.rank());
        buffer.writeInt(clan.reputation());
        buffer.writeInt(0);
        buffer.writeInt(0);
        buffer.writeInt(clan.allianceId());
        buffer.writeString(clan.allianceName());
        buffer.writeInt(clan.allianceCrestId());
        buffer.writeInt(clan.atWar());
        buffer.writeInt(0);
        buffer.writeInt(inspected.window().members().size());
        for (ClanMemberView member : inspected.window().members()) {
            buffer.writeString(member.name());
            buffer.writeInt(member.level());
            buffer.writeInt(member.classId());
            buffer.writeInt(member.female());
            buffer.writeInt(member.raceOrdinal());
            buffer.writeInt(member.online() ? member.handle() : 0);
            buffer.writeInt(member.sponsored());
        }
    }
}
