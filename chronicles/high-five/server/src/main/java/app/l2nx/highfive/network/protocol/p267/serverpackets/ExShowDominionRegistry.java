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
import app.l2nx.highfive.network.protocol.TerritoryNames;
import app.l2nx.highfive.territory.view.TerritoryView;
import app.l2nx.highfive.territory.view.TerritoryWarShown;
import app.l2nx.highfive.territory.view.TerritoryWarShown.Owner;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author GodKratos
 */
public class ExShowDominionRegistry extends ServerPacket {
    private final TerritoryWarShown event;

    public ExShowDominionRegistry(TerritoryWarShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SHOW_DOMINION_REGISTRY.writeId(this, buffer);
        final Owner owner = TerritoryNames.ownerOf(event);
        buffer.writeInt(event.territoryId());
        buffer.writeString(owner.clan());
        buffer.writeString(owner.leader());
        buffer.writeString(owner.alliance());
        buffer.writeInt(event.clans());
        buffer.writeInt(event.mercenaries());
        buffer.writeInt((int) event.start().getEpochSecond());
        buffer.writeInt((int) event.now().getEpochSecond());
        buffer.writeInt(event.clanRegistered()); // is Cancel clan registration
        buffer.writeInt(event.playerRegistered()); // is Cancel mercenaries registration
        buffer.writeInt(1); // unknown
        buffer.writeInt(event.territories().size());
        for (TerritoryView territory : event.territories()) {
            buffer.writeInt(territory.id());
            buffer.writeInt(territory.wards().size()); // wards are sent as emblems
            for (int ward : territory.wards()) {
                buffer.writeInt(ward);
            }
        }
    }
}
