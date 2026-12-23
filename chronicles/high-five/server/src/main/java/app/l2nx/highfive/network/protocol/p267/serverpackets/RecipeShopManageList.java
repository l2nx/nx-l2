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
import app.l2nx.highfive.recipe.view.WorkshopEditorShown;
import app.l2nx.network.codec.PacketWriter;

public class RecipeShopManageList extends ServerPacket {
    private final WorkshopEditorShown event;

    public RecipeShopManageList(WorkshopEditorShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.RECIPE_SHOP_MANAGE_LIST.writeId(this, buffer);
        buffer.writeInt(event.ownerHandle());
        buffer.writeInt((int) Math.min(event.adena(), Integer.MAX_VALUE));
        buffer.writeInt(!event.dwarven());
        buffer.writeInt(event.recipeIds().size());
        for (int i = 0; i < event.recipeIds().size(); i++) {
            buffer.writeInt(event.recipeIds().get(i));
            buffer.writeInt(i + 1);
        }
        RecipeShopSellList.writeOffers(event.offers(), buffer);
    }
}
