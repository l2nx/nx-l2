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

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/** Lists the products on sale with their stock of the moment it is built, since it is written on an IO thread. */
public class BuyList extends ServerPacket {
    private final int listId;
    private final List<Offer> offers;
    private final long money;
    private final double taxRate;

    public BuyList(BuyListHolder list, long currentMoney, double taxRate) {
        listId = list.getListId();
        offers = new ArrayList<>(list.getProducts().size());
        for (Product product : list.getProducts()) {
            if ((product.getCount() > 0) || !product.hasLimitedStock()) {
                offers.add(Offer.builder()
                        .item(product.getItem())
                        .count(product.getCount())
                        .price(product.getPrice())
                        .build());
            }
        }

        money = currentMoney;
        this.taxRate = taxRate;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_BUY_SELL_LIST.writeId(this, buffer);
        buffer.writeInt(0);
        buffer.writeLong(money); // current money
        buffer.writeInt(listId);
        buffer.writeShort(offers.size());
        for (Offer offer : offers) {
            final ItemTemplate item = offer.item();
            buffer.writeInt(item.getId());
            buffer.writeInt(item.getId());
            buffer.writeInt(0);
            buffer.writeLong(offer.count());
            buffer.writeShort(item.getType2());
            buffer.writeShort(item.getType1());
            buffer.writeShort(0);
            buffer.writeInt(item.getBodyPart().getMask());
            buffer.writeShort(item.getDefaultEnchantLevel());
            buffer.writeShort(0);
            buffer.writeInt(0);
            buffer.writeInt(-1);
            buffer.writeInt(-9999);
            buffer.writeShort(0);
            buffer.writeShort(0);
            for (byte i = 0; i < 6; i++) {
                buffer.writeShort(0);
            }

            buffer.writeShort(0);
            buffer.writeShort(0);
            buffer.writeShort(0);
            if ((item.getId() >= 3960) && (item.getId() <= 4026)) {
                buffer.writeLong((long) (offer.price() * RatesConfig.RATE_SIEGE_GUARDS_PRICE * (1 + taxRate)));
            } else {
                buffer.writeLong((long) (offer.price() * (1 + taxRate)));
            }
        }
    }

    @Builder(toBuilder = true)
    private record Offer(ItemTemplate item, long count, long price) {}
}
