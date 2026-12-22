/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreDeals;
import app.l2nx.highfive.trade.StoreDeals.Line;
import app.l2nx.highfive.trade.StoreList;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreRow;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class BuyFromStoreHandler implements ContextCommandHandler<Player, BuyFromStore> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player customer, BuyFromStore command) {
        final Player owner = StoreDeals.ownerIfMayDeal(customer, command.ownerHandle());
        if (owner == null) {
            return;
        }
        if (!sellsItems(owner)) {
            StoreDeals.refuseAnOldList(customer, owner);
            return;
        }
        final StoreList list = StoreLists.sellListOf(owner);
        StoreLists.trimToInventory(owner);
        // Nothing may be left of it.
        StoreDeals.closeIfEmpty(owner, list);
        final List<Line> lines = StoreLists.isStillTheOneShownTo(customer, list) ? linesOf(command, list, owner) : null;
        if (lines == null) {
            StoreDeals.refuseAnOldList(customer, owner);
            return;
        }
        if (lines.stream()
                .anyMatch(line -> StoreLists.sellableBy(owner, line.row().itemHandle()) == null)) {
            customer.tell(ServerTextShown.builder(ServerText.STORE_CANNOT_SELL_NOW)
                    .text(owner.getName())
                    .build());
            StoreDeals.refuse(customer, owner);
            return;
        }
        final Refusal refusal = StoreDeals.settle(lines, owner, customer, customer);
        if (refusal == null) {
            StoreDeals.finish(lines, list, owner, customer);
            StoreDeals.closeIfEmpty(owner, list);
            return;
        }
        if (refusal == Refusal.ADENA_LIMIT) {
            customer.tell(ServerTextShown.builder(ServerText.ADENA_LIMIT_OF_OTHER)
                    .text(owner.getName())
                    .build());
        } else {
            customer.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
        }
        StoreDeals.refuse(customer, owner);
    }

    private static boolean sellsItems(Player owner) {
        final PrivateStoreType kind = PrivateStores.kindOf(owner);
        // A store that sells buffs is of the kind PACKAGE_SELL too.
        return ((kind == PrivateStoreType.SELL) || (kind == PrivateStoreType.PACKAGE_SELL)) && !BuffSales.isOpen(owner);
    }

    /** @return {@code null} when the list is no longer the one the customer has confirmed */
    private static List<Line> linesOf(BuyFromStore command, StoreList list, Player owner) {
        final List<Line> lines = new ArrayList<>(command.rows().size());
        for (BuyFromStore.Row wanted : command.rows()) {
            final StoreRow row = list.rowOfItem(wanted.itemHandle());
            if ((row == null)
                    || (row.price() != wanted.price())
                    || (wanted.count() < 1)
                    || (row.count() < wanted.count())
                    || (list.isSoldAsAWhole() && (row.count() != wanted.count()))
                    || lines.stream().anyMatch(line -> line.row() == row)) {
                return null;
            }
            lines.add(new Line(row, owner.getInventory().getItemIncludingPending(row.itemHandle()), wanted.count()));
        }
        return list.isSoldAsAWhole() && (lines.size() != list.getRows().size()) ? null : lines;
    }
}
