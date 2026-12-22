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

import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.network.codec.PacketWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * @author UnAfraid
 */
public abstract class AbstractInventoryUpdate extends AbstractItemPacket {
    private final List<ItemInfo> items;

    protected AbstractInventoryUpdate() {
        this(new ArrayList<>(1));
    }

    protected AbstractInventoryUpdate(List<ItemInfo> items) {
        this.items = items;
    }

    /** What a take has left of the item. */
    public void addItem(Item item) {
        items.add(new ItemInfo(item, item.getCount() > 0 ? 2 : 3));
    }

    public void addNewItem(Item item) {
        items.add(new ItemInfo(item, 1));
    }

    public void addModifiedItem(Item item) {
        items.add(new ItemInfo(item, 2));
    }

    public void addRemovedItem(Item item) {
        items.add(new ItemInfo(item, 3));
    }

    protected void writeItems(PacketWriter buffer) {
        buffer.writeShort(items.size());
        for (ItemInfo item : items) {
            buffer.writeShort(item.getChange()); // Update type : 01-add, 02-modify, 03-remove
            writeItem(item, buffer);
        }
    }
}
