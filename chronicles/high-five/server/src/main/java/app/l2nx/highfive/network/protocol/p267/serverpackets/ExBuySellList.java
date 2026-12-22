/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.network.codec.PacketWriter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class ExBuySellList extends AbstractItemPacket {
    private static final int IN_A_LIST = 0;

    private final ShopSellListShown shop;
    private final ItemData items;

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_BUY_SELL_LIST.writeId(this, buffer);
        buffer.writeInt(1);
        buffer.writeShort(shop.items().size());
        for (ShopSellListShown.Row row : shop.items()) {
            writeItem(info(row.item()), buffer);
            buffer.writeLong(row.price());
        }

        buffer.writeShort(shop.refund().size());
        int position = 0;
        for (ShopSellListShown.Row row : shop.refund()) {
            writeItem(info(row.item()), buffer);
            buffer.writeInt(position++);
            buffer.writeLong(row.price());
        }
        buffer.writeByte(shop.afterDeal());
    }

    private ItemInfo info(ItemView item) {
        return new ItemInfo(item, items.getTemplate(item.itemTemplateId()), IN_A_LIST);
    }
}
