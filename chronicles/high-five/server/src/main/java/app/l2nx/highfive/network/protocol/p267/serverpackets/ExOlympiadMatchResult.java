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

import app.l2nx.highfive.mechanics.olympiad.OlympiadInfo;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.olympiad.view.OlympiadMatchDecided;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

/**
 * @author JIV
 */
public class ExOlympiadMatchResult extends ServerPacket {
    private final OlympiadMatchDecided event;

    public ExOlympiadMatchResult(OlympiadMatchDecided event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_RECEIVE_OLYMPIAD.writeId(this, buffer);
        buffer.writeInt(1); // Type 0 = Match List, 1 = Match Result
        buffer.writeInt(event.tie());
        buffer.writeString(event.winners().getFirst().name());
        writeTeam(buffer, event.winnerSide(), event.winners());
        writeTeam(buffer, event.loserSide(), event.losers());
    }

    private static void writeTeam(PacketWriter buffer, int side, List<OlympiadInfo> team) {
        buffer.writeInt(side);
        buffer.writeInt(team.size());
        for (OlympiadInfo info : team) {
            buffer.writeString(info.name());
            buffer.writeString(info.clanName());
            buffer.writeInt(info.clanId());
            buffer.writeInt(info.classId());
            buffer.writeInt(info.damage());
            buffer.writeInt(info.currentPoints());
            buffer.writeInt(info.diffPoints());
        }
    }
}
