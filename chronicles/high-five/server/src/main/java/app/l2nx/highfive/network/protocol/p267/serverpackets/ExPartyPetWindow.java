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
import app.l2nx.highfive.party.view.PartySummonView;
import app.l2nx.highfive.world.view.VitalsView;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

/** The bars of a summon in the window of the party: a new one, or one that is there already. */
@RequiredArgsConstructor
public class ExPartyPetWindow extends ServerPacket {
    private static final int NPC_ID_OFFSET = 1_000_000;

    private final boolean added;
    private final PartySummonView summon;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        (added ? ServerPackets.EX_PARTY_PET_WINDOW_ADD : ServerPackets.EX_PARTY_PET_WINDOW_UPDATE)
                .writeId(this, buffer);
        writeSummon(buffer, summon, true);
    }

    static void writeSummon(PacketWriter buffer, PartySummonView summon, boolean withOwner) {
        final VitalsView vitals = summon.vitals();
        buffer.writeInt(summon.handle());
        buffer.writeInt(summon.displayId() + NPC_ID_OFFSET);
        buffer.writeInt(summon.summonType());
        if (withOwner) {
            buffer.writeInt(summon.ownerHandle());
        }
        buffer.writeString(summon.name());
        buffer.writeInt((int) vitals.hp());
        buffer.writeInt(vitals.maxHp());
        buffer.writeInt((int) vitals.mp());
        buffer.writeInt(vitals.maxMp());
        buffer.writeInt(summon.level());
    }
}
