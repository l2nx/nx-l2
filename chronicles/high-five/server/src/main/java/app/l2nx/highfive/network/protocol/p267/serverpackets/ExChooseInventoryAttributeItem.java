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

import app.l2nx.highfive.enchant.view.AttributeWindowShown;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author Kerberos
 */
public class ExChooseInventoryAttributeItem extends ServerPacket {
    private final AttributeWindowShown window;

    public ExChooseInventoryAttributeItem(AttributeWindowShown window) {
        this.window = window;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_CHOOSE_INVENTORY_ATTRIBUTE_ITEM.writeId(this, buffer);
        final byte attribute = window.attribute();
        buffer.writeInt(window.stoneTemplateId());

        // Structure for now
        // Must be 0x01 for stone/crystal attribute type
        buffer.writeInt(attribute == Elementals.FIRE); // Fire
        buffer.writeInt(attribute == Elementals.WATER); // Water
        buffer.writeInt(attribute == Elementals.WIND); // Wind
        buffer.writeInt(attribute == Elementals.EARTH); // Earth
        buffer.writeInt(attribute == Elementals.HOLY); // Holy
        buffer.writeInt(attribute == Elementals.DARK); // Unholy
        buffer.writeInt(window.level()); // Item max attribute level
    }
}
