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

import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

public class WareHouseWithdrawalList extends AbstractItemPacket {
    private final int type;
    private final long adena;
    private final List<ItemInfo> items;

    /** @param adena what the player carries */
    public WareHouseWithdrawalList(int type, long adena, List<ItemInfo> items) {
        this.type = type;
        this.adena = adena;
        this.items = items;
    }

    /** Both windows and the sorted list name a warehouse by the same number. */
    public static int typeOf(WarehouseKind kind) {
        return switch (kind) {
            case OWN, FREIGHT -> 1;
            case CLAN -> 4;
        };
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.WAREHOUSE_WITHDRAW_LIST.writeId(this, buffer);
        buffer.writeShort(type);
        buffer.writeLong(adena);
        buffer.writeShort(items.size());
        for (ItemInfo item : items) {
            writeItem(item, buffer);
            buffer.writeInt(item.getObjectId());
        }
    }
}
