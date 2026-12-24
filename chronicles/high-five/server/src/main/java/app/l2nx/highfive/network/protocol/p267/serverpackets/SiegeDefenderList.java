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
import app.l2nx.highfive.network.protocol.DefenderStandings;
import app.l2nx.highfive.siege.view.SiegeClanView;
import app.l2nx.highfive.siege.view.SiegeDefendersShown;
import app.l2nx.network.codec.PacketWriter;

/**
 * Populates the Siege Defender List in the SiegeInfo Window<br>
 * <br>
 * c = 0xcb<br>
 * d = CastleID<br>
 * d = unknown (0)<br>
 * d = unknown (1)<br>
 * d = unknown (0)<br>
 * d = Number of Defending Clans?<br>
 * d = Number of Defending Clans<br>
 * { //repeats<br>
 * d = ClanID<br>
 * S = ClanName<br>
 * S = ClanLeaderName<br>
 * d = ClanCrestID<br>
 * d = signed time (seconds)<br>
 * d = Type -> Owner = 0x01 || Waiting = 0x02 || Accepted = 0x03<br>
 * d = AllyID<br>
 * S = AllyName<br>
 * S = AllyLeaderName<br>
 * d = AllyCrestID<br>
 * @author KenM
 */
public class SiegeDefenderList extends ServerPacket {
    private final SiegeDefendersShown event;

    public SiegeDefenderList(SiegeDefendersShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.CASTLE_SIEGE_DEFENDER_LIST.writeId(this, buffer);
        buffer.writeInt(event.castleId());
        buffer.writeInt(0);
        buffer.writeInt(1);
        buffer.writeInt(0);
        buffer.writeInt(event.clans().size());
        buffer.writeInt(event.clans().size());
        for (SiegeDefendersShown.Defender defender : event.clans()) {
            final SiegeClanView clan = defender.clan();
            buffer.writeInt(clan.clanId());
            buffer.writeString(clan.name());
            buffer.writeString(clan.leader());
            buffer.writeInt(clan.crestId());
            buffer.writeInt(0); // when it was registered: not kept
            buffer.writeInt(DefenderStandings.of(defender.standing()));
            buffer.writeInt(clan.allianceId());
            buffer.writeString(clan.allianceName());
            buffer.writeString(null); // the leader of the alliance
            buffer.writeInt(clan.allianceCrestId());
        }
    }
}
