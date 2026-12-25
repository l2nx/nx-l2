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
package app.l2nx.highfive.mechanics.buylist;

import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.xml.BuyListStockAggregate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.model.BuylistStock;
import app.l2nx.highfive.taskmanagers.BuyListTaskManager;
import java.util.Optional;
import java.util.UUID;

/**
 * @author NosBit
 */
@SingleWriter
public class Product {
    private static final UUID STOCK_ID = AggregateIds.named(BuyListStockAggregate.TYPE);

    private final int buyListId;

    private final ItemTemplate item;

    private final long price;

    private final long restockDelay;

    private final long maxCount;

    // Only a product with limited stock counts.
    private long count;

    // Its stock has a row: it was stored, sold or restocked.
    private boolean stocked;

    public Product(int buyListId, ItemTemplate item, long price, long restockDelay, long maxCount) {
        this.buyListId = buyListId;
        this.item = item;
        this.price = price;
        this.restockDelay = restockDelay * 60000;
        this.maxCount = maxCount;
        count = maxCount;
    }

    public ItemTemplate getItem() {
        WorldPartition.assertOwner();
        return item;
    }

    public long getMaxCount() {
        WorldPartition.assertOwner();
        return maxCount;
    }

    public int getItemId() {
        WorldPartition.assertOwner();
        return itemId();
    }

    /** Never changes: a list is put together off the loop, before the world knows it. */
    int itemId() {
        return item.getId();
    }

    public long getPrice() {
        WorldPartition.assertOwner();
        return price < 0 ? item.getReferencePrice() : price;
    }

    public long getCount() {
        WorldPartition.assertOwner();
        return hasLimitedStock() ? count : 0;
    }

    public void setCount(long currentCount) {
        WorldPartition.assertOwner();
        count = currentCount;
    }

    /** Of a product with limited stock, at most what is left. */
    public void decreaseCount(long value) {
        WorldPartition.assertOwner();
        BuyListTaskManager.getInstance().add(this, ClockBridge.wallMillis() + restockDelay);

        count -= value;
        keepStock();
    }

    public boolean hasLimitedStock() {
        WorldPartition.assertOwner();
        return maxCount > -1;
    }

    public void restartRestockTask(long nextRestockTime) {
        WorldPartition.assertOwner();
        if (nextRestockTime > ClockBridge.wallMillis()) {
            BuyListTaskManager.getInstance().update(this, nextRestockTime);
        } else {
            restock();
        }
    }

    public void restock() {
        WorldPartition.assertOwner();
        count = maxCount;
        keepStock();
    }

    /** The stock is a state the purchase buys: inside its move it commits with the price. */
    private void keepStock() {
        stocked = true;
        WorldPartition.writeBehind().join(STOCK_ID);
    }

    /** Takes the stock of the row the load read, or of the product a reload replaced. */
    public void restoreStock(long storedCount, long restocksAt) {
        WorldPartition.assertOwner();
        stocked = true;
        if (storedCount < maxCount) {
            count = storedCount;
            restartRestockTask(restocksAt);
        }
    }

    /** @return empty for a product whose stock has no row */
    public Optional<BuylistStock> stockRow() {
        WorldPartition.assertOwner();
        if (!stocked) {
            return Optional.empty();
        }
        return Optional.of(BuylistStock.builder()
                .id(new BuylistStock.Key(buyListId, item.getId()))
                .stockCount(getCount())
                .restocksAt(instantOrNull(BuyListTaskManager.getInstance().getRestockDelay(this)))
                .build());
    }
}
