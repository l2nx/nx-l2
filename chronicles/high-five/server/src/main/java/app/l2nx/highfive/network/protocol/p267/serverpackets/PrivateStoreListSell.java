/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.SellBuffsManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeItem;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.network.codec.PacketWriter;

public class PrivateStoreListSell extends AbstractItemPacket {
    private final Player player;
    private final Player seller;

    public PrivateStoreListSell(Player player, Player seller) {
        this.player = player;
        this.seller = seller;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        if (BuffSales.isOpen(seller)) {
            SellBuffsManager.getInstance().sendBuffMenu(player, seller, 0);
        } else {
            ServerPackets.PRIVATE_STORE_SELL_LIST.writeId(this, buffer);
            buffer.writeInt(seller.getObjectId());
            buffer.writeInt(seller.getSellList().isPackaged());
            buffer.writeLong(player.getAdena());
            buffer.writeInt(seller.getSellList().getItems().size());
            for (TradeItem item : seller.getSellList().getItems()) {
                writeItem(item, buffer);
                buffer.writeLong(item.getPrice());
                buffer.writeLong(item.getItem().getReferencePrice() * 2);
            }
        }
    }
}
