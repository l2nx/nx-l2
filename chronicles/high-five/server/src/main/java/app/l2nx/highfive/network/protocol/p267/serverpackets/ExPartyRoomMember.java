/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.matching.view.RoomMembersShown;
import app.l2nx.highfive.matching.view.SeekingPlayer;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik
 */
@RequiredArgsConstructor
public class ExPartyRoomMember extends ServerPacket {
    private final RoomMembersShown members;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_PARTY_ROOM_MEMBER.writeId(this, buffer);
        buffer.writeInt(members.viewer().ordinal());
        buffer.writeInt(members.members().size());
        for (RoomMembersShown.Member member : members.members()) {
            writeMember(buffer, member);
            buffer.writeInt(0); // The reflections the member may not enter yet: not checked against this client.
        }
    }

    static void writeMember(PacketWriter buffer, RoomMembersShown.Member member) {
        final SeekingPlayer player = member.player();
        buffer.writeInt(member.handle());
        buffer.writeString(player.name());
        buffer.writeInt(player.classId());
        buffer.writeInt(player.level());
        buffer.writeInt(player.region());
        buffer.writeInt(member.standing().ordinal());
    }
}
