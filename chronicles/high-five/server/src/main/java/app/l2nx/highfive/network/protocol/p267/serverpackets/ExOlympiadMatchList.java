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

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown.Match;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author mrTJO
 */
public class ExOlympiadMatchList extends ServerPacket {
    private final OlympiadMatchesShown event;

    public ExOlympiadMatchList(OlympiadMatchesShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_RECEIVE_OLYMPIAD.writeId(this, buffer);
        buffer.writeInt(0); // Type 0 = Match List, 1 = Match Result
        buffer.writeInt(event.matches().size());
        buffer.writeInt(0);
        for (Match match : event.matches()) {
            buffer.writeInt(match.stadium());
            buffer.writeInt(
                    switch (match.type()) {
                        case NON_CLASSED -> 1;
                        case CLASSED -> 2;
                        case TEAMS -> -1;
                        case OTHER -> 0;
                    });
            buffer.writeInt(match.fighting() ? 2 : 1); // 1 = Standby, 2 = Playing
            buffer.writeString(match.first());
            buffer.writeString(match.second());
        }
    }
}
