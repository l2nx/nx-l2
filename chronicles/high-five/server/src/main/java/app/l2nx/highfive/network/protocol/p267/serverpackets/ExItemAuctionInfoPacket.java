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

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown.Next;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author Forsaiken
 */
public class ExItemAuctionInfoPacket extends AbstractItemPacket {
    private static final int IN_A_LIST = 0;

    private final ItemAuctionShown event;
    private final ItemData items;

    public ExItemAuctionInfoPacket(ItemAuctionShown event, ItemData items) {
        this.event = event;
        this.items = items;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_ITEM_AUCTION_INFO.writeId(this, buffer);
        buffer.writeByte(!event.refreshed());
        buffer.writeInt(event.auctioneerId());
        buffer.writeLong(event.price());
        buffer.writeInt((int) event.timeLeft().toSeconds());
        writeItem(event.item(), buffer);
        final Next next = event.next();
        if (next != null) {
            buffer.writeLong(next.price());
            buffer.writeInt((int) next.start().getEpochSecond());
            writeItem(next.item(), buffer);
        }
    }

    private void writeItem(ItemView item, PacketWriter buffer) {
        writeItem(new ItemInfo(item, items.getTemplate(item.itemTemplateId()), IN_A_LIST), buffer);
    }
}
