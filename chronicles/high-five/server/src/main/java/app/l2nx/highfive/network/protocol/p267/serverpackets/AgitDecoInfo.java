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
import app.l2nx.highfive.residence.view.ClanHallDecorationShown;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author Steuf
 */
public class AgitDecoInfo extends ServerPacket {
    private final ClanHallDecorationShown event;

    public AgitDecoInfo(ClanHallDecorationShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.AGIT_DECO_INFO.writeId(this, buffer);
        buffer.writeInt(event.clanHallId());
        buffer.writeByte(event.hp()); // fireplace
        buffer.writeByte(event.mp()); // carpet
        buffer.writeByte(event.mp()); // statue
        buffer.writeByte(event.exp()); // chandelier
        buffer.writeByte(event.teleport()); // mirror
        buffer.writeByte(0); // crystal
        buffer.writeByte(event.curtains());
        buffer.writeByte(event.items()); // magic curtain
        buffer.writeByte(event.support());
        buffer.writeByte(event.support()); // flag
        buffer.writeByte(event.platform());
        buffer.writeByte(event.items());
    }
}
