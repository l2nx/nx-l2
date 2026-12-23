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

import app.l2nx.highfive.clan.view.AllianceShown;
import app.l2nx.highfive.clan.view.AllianceShown.AlliedClan;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class AllianceInfo extends ServerPacket {
    private final AllianceShown alliance;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.ALLIANCE_INFO.writeId(this, buffer);
        buffer.writeString(alliance.name());
        buffer.writeInt(alliance.members());
        buffer.writeInt(alliance.online());
        buffer.writeString(alliance.leadingClanName());
        buffer.writeString(alliance.leaderName());
        buffer.writeInt(alliance.clans().size());
        for (AlliedClan clan : alliance.clans()) {
            buffer.writeString(clan.name());
            buffer.writeInt(0);
            buffer.writeInt(clan.level());
            buffer.writeString(clan.leaderName());
            buffer.writeInt(clan.members());
            buffer.writeInt(clan.online());
        }
    }
}
