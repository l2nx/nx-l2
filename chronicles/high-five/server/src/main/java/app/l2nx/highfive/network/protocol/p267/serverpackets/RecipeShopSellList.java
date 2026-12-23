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

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.view.WorkshopShown;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

public class RecipeShopSellList extends ServerPacket {
    private final WorkshopShown event;

    public RecipeShopSellList(WorkshopShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.RECIPE_SHOP_SELL_LIST.writeId(this, buffer);
        buffer.writeInt(event.masterHandle());
        buffer.writeInt(event.mp());
        buffer.writeInt(event.maxMp());
        buffer.writeLong(event.adena());
        writeOffers(event.offers(), buffer);
    }

    static void writeOffers(List<WorkshopOffer> offers, PacketWriter buffer) {
        buffer.writeInt(offers.size());
        for (WorkshopOffer offer : offers) {
            buffer.writeInt(offer.recipeId());
            // Of unknown meaning.
            buffer.writeInt(0);
            buffer.writeLong(offer.price());
        }
    }
}
