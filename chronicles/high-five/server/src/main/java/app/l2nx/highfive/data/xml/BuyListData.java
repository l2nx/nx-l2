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
package app.l2nx.highfive.data.xml;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;

import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.reload.Reload;
import app.l2nx.highfive.repository.item.BuylistStockRepository;
import app.l2nx.highfive.repository.item.model.BuylistStock;
import app.l2nx.highfive.taskmanagers.BuyListTaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/**
 * Loads buy lists for NPCs.
 * @author NosBit
 */
@Slf4j
@Component
public class BuyListData implements Reload<BuyLists> {
    private static final UUID STOCK_ID = AggregateIds.named(BuyListStockAggregate.TYPE);

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static BuyListData instance;

    private BuyLists buyLists = new BuyLists(Map.of(), List.of());

    private final BuylistStockRepository buylistStockRepository;
    private final JdbcAggregateOperations template;

    public BuyListData(BuylistStockRepository buylistStockRepository, JdbcAggregateOperations template) {
        this.buylistStockRepository = buylistStockRepository;
        this.template = template;
        instance = this;
    }

    /** At the start: a bad file is skipped, the other shops open. */
    public void load() {
        swap(reader(false).read());
    }

    @Override
    public BuyLists read() {
        return reader(true).read();
    }

    BuyListReader reader(boolean refusesBadFiles) {
        return new BuyListReader(refusesBadFiles);
    }

    /** Keeps the stock memory holds, which the rows lag until the next save; the first load has none. */
    @Override
    public void swap(BuyLists loaded) {
        final List<BuylistStock> kept = stockRows();
        // The old products would restock and overwrite the stock the new ones take.
        BuyListTaskManager.getInstance().clear();
        for (BuylistStock stock : kept) {
            final BuyListHolder buyList = loaded.byId().get(stock.id().buylistId());
            final Product product = buyList == null
                    ? null
                    : buyList.getProductByItemId(stock.id().itemTemplateId());
            if (product != null) {
                product.restoreStock(stock.stockCount(), epochMillisOrZero(stock.restocksAt()));
            }
        }
        buyLists = loaded;
        log.info("Loaded {} buyLists.", buyLists.byId().size());
    }

    /** Reads the stock once, after the first load; the rows read are the first saved-rows of the aggregate. */
    @StartupPass
    public void restoreStock() {
        WorldPartition.assertOwner();
        restoreStock(buyLists);
    }

    @StartupPass
    void restoreStock(BuyLists loaded) {
        final List<BuylistStock> stored = buylistStockRepository.findAll();
        for (BuylistStock stock : stored) {
            final int buyListId = stock.id().buylistId();
            final BuyListHolder buyList = loaded.byId().get(buyListId);
            if (buyList == null) {
                log.warn("BuyList found in database but not loaded from xml! BuyListId: {}", buyListId);
                continue;
            }

            final int itemId = stock.id().itemTemplateId();
            final Product product = buyList.getProductByItemId(itemId);
            if (product == null) {
                log.warn(
                        "ItemId found in database but not loaded from xml! BuyListId: {} ItemId: {}",
                        buyListId,
                        itemId);
                continue;
            }

            product.restoreStock(stock.stockCount(), epochMillisOrZero(stock.restocksAt()));
        }

        buyLists = loaded;
        WorldPartition.writeBehind()
                .register(new BuyListStockAggregate(
                        STOCK_ID,
                        List.of(AggregatePart.keyed(
                                "buylist_stocks",
                                stored,
                                this::stockRows,
                                BuylistStock::id,
                                new TemplatePartWriter<>(template),
                                buylistStockRepository::findAll))));
    }

    public List<BuylistStock> stockRows() {
        WorldPartition.assertOwner();
        final List<BuylistStock> rows = new ArrayList<>();
        for (Product product : buyLists.limited()) {
            product.stockRow().ifPresent(rows::add);
        }
        return rows;
    }

    public BuyListHolder getBuyList(int listId) {
        return buyLists.byId().get(listId);
    }

    // TODO: callers receive the bean through their constructor (#41).
    public static BuyListData getInstance() {
        final BuyListData current = instance;
        if (current == null) {
            throw new IllegalStateException("BuyListData is used before the Spring context created it.");
        }
        return current;
    }
}
