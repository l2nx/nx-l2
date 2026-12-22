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
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.world.combat.Relation;
import app.l2nx.highfive.world.combat.Relations;
import app.l2nx.network.codec.PacketWriter;
import java.util.Map;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class RelationChanged extends ServerPacket {
    private static final int HAS_PARTY = 0x00020;
    /** By the place in the party: the leader, then the members. */
    private static final int[] PARTY_PLACES = {0x10, 0x8, 0x7, 0x6, 0x5, 0x4, 0x3, 0x2, 0x1};

    private static final Map<Relation, Integer> BITS = Map.ofEntries(
            Map.entry(Relation.CLAN_MEMBER, 0x00040),
            Map.entry(Relation.CLAN_LEADER, 0x00080),
            Map.entry(Relation.SAME_CLAN, 0x00100),
            Map.entry(Relation.IN_SIEGE, 0x00200),
            Map.entry(Relation.SIEGE_ATTACKER, 0x00400),
            Map.entry(Relation.SIEGE_ALLY, 0x00800),
            Map.entry(Relation.SIEGE_ENEMY, 0x01000),
            Map.entry(Relation.MUTUAL_WAR, 0x0c000),
            Map.entry(Relation.ONE_SIDED_WAR, 0x08000),
            Map.entry(Relation.ALLIANCE_MEMBER, 0x10000),
            Map.entry(Relation.TERRITORY_WAR, 0x80000));

    private final RelationShown shown;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.RELATION_CHANGED.writeId(this, buffer);
        buffer.writeInt(1);
        buffer.writeInt(shown.handle());
        buffer.writeInt(bits(shown.relations()));
        buffer.writeInt(shown.attackable());
        buffer.writeInt(shown.karma());
        buffer.writeInt(shown.pvpFlag());
    }

    private static int bits(Relations relations) {
        final Integer place = relations.partyPlace();
        int bits = place == null ? 0 : HAS_PARTY | PARTY_PLACES[place];
        for (Map.Entry<Relation, Integer> bit : BITS.entrySet()) {
            if (relations.has(bit.getKey())) {
                bits |= bit.getValue();
            }
        }
        return bits;
    }
}
