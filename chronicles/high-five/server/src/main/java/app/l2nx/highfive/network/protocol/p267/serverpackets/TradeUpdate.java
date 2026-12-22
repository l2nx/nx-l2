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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeItem;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author daemon
 */
public class TradeUpdate extends AbstractItemPacket {
    private final ItemInfo item;
    private final long left;

    public TradeUpdate(Player player, TradeItem item) {
        this(
                new ItemInfo(item),
                player.getInventory().getItemByObjectId(item.getObjectId()).getCount() - item.getCount());
    }

    /** @param left how many of the item the player keeps */
    public TradeUpdate(ItemInfo item, long left) {
        this.item = item;
        this.left = left;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.TRADE_UPDATE.writeId(this, buffer);
        buffer.writeShort(1);
        buffer.writeShort((left > 0) && item.getItem().isStackable() ? 3 : 2);
        writeTradeItem(item, buffer);
    }
}
