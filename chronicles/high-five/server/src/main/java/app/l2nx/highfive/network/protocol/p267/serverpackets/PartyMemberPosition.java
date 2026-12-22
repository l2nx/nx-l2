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

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.party.view.PartyPositionsShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class PartyMemberPosition extends ServerPacket {
    private final PartyPositionsShown positions;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.PARTY_MEMBER_POSITION.writeId(this, buffer);
        buffer.writeInt(positions.places().size());
        for (PartyPositionsShown.Place place : positions.places()) {
            final Location location = place.location();
            buffer.writeInt(place.handle());
            buffer.writeInt(location.getX());
            buffer.writeInt(location.getY());
            buffer.writeInt(location.getZ());
        }
    }
}
