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

import app.l2nx.highfive.manor.view.SeedsForSaleShown;
import app.l2nx.highfive.manor.view.SeedsForSaleShown.Offer;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author l3x
 */
public class BuyListSeed extends ServerPacket {
    private final SeedsForSaleShown event;

    public BuyListSeed(SeedsForSaleShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.BUY_LIST_SEED.writeId(this, buffer);
        buffer.writeLong(event.adena());
        buffer.writeInt(event.castleId());
        buffer.writeShort(event.offers().size());
        for (Offer offer : event.offers()) {
            buffer.writeInt(offer.seedId());
            buffer.writeInt(offer.seedId());
            buffer.writeInt(0);
            buffer.writeLong(offer.count());
            buffer.writeShort(5); // Custom Type 2
            buffer.writeShort(0); // Custom Type 1
            buffer.writeShort(0); // Equipped
            buffer.writeInt(0); // Body Part
            buffer.writeShort(0); // Enchant
            buffer.writeShort(0); // Custom Type
            buffer.writeInt(0); // Augment
            buffer.writeInt(-1); // Mana
            buffer.writeInt(-9999); // Time
            buffer.writeShort(0); // Element Type
            buffer.writeShort(0); // Element Power
            for (byte i = 0; i < 6; i++) {
                buffer.writeShort(0);
            }

            // Enchant Effects
            buffer.writeShort(0);
            buffer.writeShort(0);
            buffer.writeShort(0);
            buffer.writeLong(offer.price());
        }
    }
}
