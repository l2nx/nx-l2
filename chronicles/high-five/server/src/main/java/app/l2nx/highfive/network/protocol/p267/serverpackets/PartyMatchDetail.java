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

import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik
 */
@RequiredArgsConstructor
public class PartyMatchDetail extends ServerPacket {
    private final RoomShown room;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.PARTY_ROOM_INFO.writeId(this, buffer);
        buffer.writeInt(room.id());
        buffer.writeInt(room.maxMembers());
        buffer.writeInt(room.minLevel());
        buffer.writeInt(room.maxLevel());
        buffer.writeInt(room.lootType());
        buffer.writeInt(room.region());
        buffer.writeString(room.title());
        buffer.writeShort(59064); // Meaning unknown.
    }
}
