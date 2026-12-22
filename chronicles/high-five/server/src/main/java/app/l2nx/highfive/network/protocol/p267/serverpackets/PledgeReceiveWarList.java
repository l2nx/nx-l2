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

import app.l2nx.highfive.clan.view.WarsShown;
import app.l2nx.highfive.clan.view.WarsShown.War;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class PledgeReceiveWarList extends ServerPacket {
    private final WarsShown event;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        final int tab = event.against() ? 1 : 0;
        ServerPackets.PLEDGE_RECEIVE_WAR_LIST.writeId(this, buffer);
        buffer.writeInt(tab);
        buffer.writeInt(0); // page
        buffer.writeInt(event.wars().size());
        for (War war : event.wars()) {
            buffer.writeString(war.clanName());
            buffer.writeInt(tab);
            buffer.writeInt(tab);
        }
    }
}
