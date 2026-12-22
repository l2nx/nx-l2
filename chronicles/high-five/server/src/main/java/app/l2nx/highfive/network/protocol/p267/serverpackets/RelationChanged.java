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
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class RelationChanged extends ServerPacket {
    /** The length of the frame, the opcode and the number of entries. */
    private static final int HEAD = 7;

    private static final int ENTRY = 20;
    private static final int HAS_PARTY = 0x00020;
    /** By the place in the party: the leader, then the members. */
    private static final int[] PARTY_PLACES = {0x10, 0x8, 0x7, 0x6, 0x5, 0x4, 0x3, 0x2, 0x1};

    // By the ordinal: written for one viewer at a time, thousands of them in a pass.
    private static final Relation[] RELATIONS = Relation.values();
    private static final int[] BITS =
            Arrays.stream(RELATIONS).mapToInt(RelationChanged::bitOf).toArray();

    private final List<RelationShown> relations;

    @Override
    protected int sizeHint() {
        return HEAD + ENTRY * relations.size();
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.RELATION_CHANGED.writeId(this, buffer);
        buffer.writeInt(relations.size());
        for (RelationShown shown : relations) {
            buffer.writeInt(shown.handle());
            buffer.writeInt(bits(shown.relations()));
            buffer.writeInt(shown.attackable());
            buffer.writeInt(shown.karma());
            buffer.writeInt(shown.pvpFlag());
        }
    }

    private static int bits(Relations relations) {
        final Integer place = relations.partyPlace();
        int bits = place == null ? 0 : HAS_PARTY | PARTY_PLACES[place];
        for (int i = 0; i < RELATIONS.length; i++) {
            if (relations.has(RELATIONS[i])) {
                bits |= BITS[i];
            }
        }
        return bits;
    }

    private static int bitOf(Relation relation) {
        return switch (relation) {
            case CLAN_MEMBER -> 0x00040;
            case CLAN_LEADER -> 0x00080;
            case SAME_CLAN -> 0x00100;
            case IN_SIEGE -> 0x00200;
            case SIEGE_ATTACKER -> 0x00400;
            case SIEGE_ALLY -> 0x00800;
            case SIEGE_ENEMY -> 0x01000;
            case ONE_SIDED_WAR -> 0x08000;
            case MUTUAL_WAR -> 0x0c000;
            case ALLIANCE_MEMBER -> 0x10000;
            case TERRITORY_WAR -> 0x80000;
        };
    }
}
