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
import app.l2nx.highfive.replication.view.NpcShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ServerObjectInfo extends ServerPacket {
    private final NpcShown npc;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SERVER_OBJECT_INFO.writeId(this, buffer);
        buffer.writeInt(npc.handle());
        buffer.writeInt(npc.looks().displayId() + NpcInfo.NPC_ID_OFFSET);
        buffer.writeString(npc.looks().name());
        buffer.writeInt(npc.attackable());
        buffer.writeInt(npc.place().x());
        buffer.writeInt(npc.place().y());
        buffer.writeInt(npc.place().z());
        buffer.writeInt(npc.place().heading());
        buffer.writeDouble(1.0); // movement multiplier
        buffer.writeDouble(1.0); // attack speed multiplier
        buffer.writeDouble(npc.looks().collisionRadius());
        buffer.writeDouble(npc.looks().collisionHeight());
        buffer.writeInt(npc.attackable() ? (int) npc.vitals().hp() : 0);
        buffer.writeInt(npc.attackable() ? npc.vitals().maxHp() : 0);
        buffer.writeInt(1); // object type
        buffer.writeInt(0); // special effects
    }
}
