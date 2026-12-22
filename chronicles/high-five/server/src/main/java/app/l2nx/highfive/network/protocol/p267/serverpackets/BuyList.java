/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class BuyList extends ServerPacket {
    private final ShopOffersShown shop;
    private final ItemData items;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_BUY_SELL_LIST.writeId(this, buffer);
        buffer.writeInt(0);
        buffer.writeLong(shop.adena());
        buffer.writeInt(shop.listId());
        buffer.writeShort(shop.offers().size());
        for (ShopOffersShown.Offer offer : shop.offers()) {
            final ItemTemplate item = items.getTemplate(offer.itemTemplateId());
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
            buffer.writeLong(offer.price());
        }
    }
}
