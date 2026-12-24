/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static app.l2nx.highfive.repository.LegacyValues.textOrNull;

import app.l2nx.highfive.data.sql.OfflineTraderTable;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreRow;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What is saved of a store whose owner has left, so that it is open again after a restart. */
public final class OfflineStores {
    private static final ComponentKey<Left> LEFT = ComponentKey.of(Left.class);

    private OfflineStores() {}

    /** @param since on the clock of the wall: the days a store may stay open are counted through restarts */
    private record Left(long since) {}

    public static void begin(Player owner, long since) {
        LEFT.attach(owner, new Left(since));
    }

    public static boolean isLeft(Player owner) {
        return LEFT.get(owner) != null;
    }

    /** @return empty while the character runs no store offline */
    public static Optional<OfflineTrade> rowOf(Player owner) {
        if (!isRunning(owner)) {
            return Optional.empty();
        }
        final String title = switch (PrivateStores.kindOf(owner)) {
            case BUY -> StoreLists.buyListOf(owner).getTitle();
            case MANUFACTURE -> Workshops.titleOf(owner);
            default -> StoreLists.sellListOf(owner).getTitle();
        };
        return Optional.of(OfflineTrade.builder()
                .characterId(owner.getCharacterId())
                .startedAt(Instant.ofEpochMilli(LEFT.require(owner).since()))
                .storeType(BuffSales.isOpen(owner) ? PrivateStoreType.SELL_BUFFS : PrivateStores.kindOf(owner))
                .title(textOrNull(title))
                .build());
    }

    /** @return of a sell list only the items the character holds */
    public static List<OfflineTradeItem> itemRowsOf(Player owner) {
        final List<OfflineTradeItem> rows = new ArrayList<>();
        if (!isRunning(owner)) {
            return rows;
        }
        switch (PrivateStores.kindOf(owner)) {
            case BUY -> {
                for (StoreRow row : StoreLists.buyListOf(owner).getRows()) {
                    rows.add(item(owner, null, row.itemTemplateId(), row.count(), row.price(), rows));
                }
            }
            case MANUFACTURE -> {
                for (WorkshopOffer offer : Workshops.offersOf(owner)) {
                    rows.add(item(owner, null, offer.recipeId(), 0, offer.price(), rows));
                }
            }
            default -> {
                if (BuffSales.isOpen(owner)) {
                    for (BuffOffer buff : BuffSales.offersOf(owner)) {
                        rows.add(item(owner, null, buff.skillId(), 0, buff.price(), rows));
                    }
                } else {
                    for (StoreRow row : StoreLists.sellListOf(owner).getRows()) {
                        owner.findHeldItemId(row.itemHandle())
                                .ifPresent(id -> rows.add(item(owner, id, null, row.count(), row.price(), rows)));
                    }
                }
            }
        }
        return rows;
    }

    private static boolean isRunning(Player owner) {
        return isLeft(owner) && OfflineTraderTable.isStoreKept(PrivateStores.kindOf(owner));
    }

    private static OfflineTradeItem item(
            Player owner, UUID itemId, Integer targetId, long count, long price, List<OfflineTradeItem> listed) {
        return OfflineTradeItem.builder()
                .id(OfflineTradeItem.Key.builder()
                        .characterId(owner.getCharacterId())
                        .itemId(itemId)
                        .targetId(targetId)
                        .build())
                .itemCount(count)
                .price(price)
                .sortOrder(listed.size() + 1)
                .build();
    }
}
