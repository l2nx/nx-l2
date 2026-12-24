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
import app.l2nx.highfive.shop.view.TryOnOffersShown;
import app.l2nx.network.codec.PacketWriter;

/** The try-on items are filtered at construction because the packet is written on an IO thread. */
public class ShopPreviewList extends ServerPacket {
    private static final int UNKNOWN = 0x13C0;

    private final TryOnOffersShown event;
    private final ItemData items;

    public ShopPreviewList(TryOnOffersShown event, ItemData items) {
        this.event = event;
        this.items = items;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SHOP_PREVIEW_LIST.writeId(this, buffer);
        buffer.writeInt(UNKNOWN);
        buffer.writeLong(event.adena());
        buffer.writeInt(event.listId());
        buffer.writeShort(event.itemTemplateIds().size());
        for (int itemTemplateId : event.itemTemplateIds()) {
            final ItemTemplate item = items.getTemplate(itemTemplateId);
            buffer.writeInt(itemTemplateId);
            buffer.writeShort(item.getType2());
            buffer.writeShort(item.getBodyPart().getMask());
            buffer.writeLong(event.price());
        }
    }
}
