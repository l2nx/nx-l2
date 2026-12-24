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
import app.l2nx.highfive.siege.view.SiegeClanView;
import app.l2nx.highfive.siege.view.SiegeShown;
import app.l2nx.network.codec.PacketWriter;
import java.time.Instant;

/**
 * Shows the Siege Info<br>
 * <br>
 * c = c9<br>
 * d = CastleID<br>
 * d = Show Owner Controls (0x00 default || >=0x02(mask?) owner)<br>
 * d = Owner ClanID<br>
 * S = Owner ClanName<br>
 * S = Owner Clan LeaderName<br>
 * d = Owner AllyID<br>
 * S = Owner AllyName<br>
 * d = current time (seconds)<br>
 * d = Siege time (seconds) (0 for selectable)<br>
 * d = (UNKNOW) Siege Time Select Related?
 * @author KenM
 */
public class SiegeInfo extends ServerPacket {
    private final SiegeShown event;

    public SiegeInfo(SiegeShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.CASTLE_SIEGE_INFO.writeId(this, buffer);
        final SiegeClanView owner = event.owner();
        buffer.writeInt(event.residenceId());
        buffer.writeInt(event.lord());
        buffer.writeInt(owner == null ? 0 : owner.clanId());
        buffer.writeString(owner == null ? null : owner.name());
        buffer.writeString(owner == null ? null : owner.leader());
        buffer.writeInt(owner == null ? 0 : owner.allianceId());
        buffer.writeString(owner == null ? null : owner.allianceName());
        buffer.writeInt((int) event.now().getEpochSecond());
        buffer.writeInt(event.date() == null ? 0 : (int) event.date().getEpochSecond());
        buffer.writeInt(event.choices().size());
        for (Instant choice : event.choices()) {
            buffer.writeInt((int) choice.getEpochSecond());
        }
    }
}
