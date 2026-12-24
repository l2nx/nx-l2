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

import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.manor.view.SeedProductionShown.Row;
import app.l2nx.highfive.manor.view.SeedTraits;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author l3x
 */
public class ExShowSeedInfo extends ServerPacket {
    private final SeedProductionShown event;

    public ExShowSeedInfo(SeedProductionShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_SHOW_SEED_INFO.writeId(this, buffer);
        buffer.writeByte(event.readOnly()); // Hide "Seed Purchase" button
        buffer.writeInt(event.castleId());
        buffer.writeInt(0); // Unknown
        buffer.writeInt(event.rows().size());
        for (Row row : event.rows()) {
            buffer.writeInt(row.seedId());
            buffer.writeLong(row.left());
            buffer.writeLong(row.planned());
            buffer.writeLong(row.price());
            writeTraits(buffer, row.traits());
        }
    }

    static void writeTraits(PacketWriter buffer, SeedTraits traits) {
        buffer.writeInt(traits.level());
        writeRewards(buffer, traits);
    }

    static void writeRewards(PacketWriter buffer, SeedTraits traits) {
        buffer.writeByte(1); // Reward 1
        buffer.writeInt(traits.reward1());
        buffer.writeByte(1); // Reward 2
        buffer.writeInt(traits.reward2());
    }
}
