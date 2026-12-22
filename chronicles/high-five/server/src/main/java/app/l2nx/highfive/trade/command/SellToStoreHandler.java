/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreDeals;
import app.l2nx.highfive.trade.StoreDeals.Line;
import app.l2nx.highfive.trade.StoreList;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreRow;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class SellToStoreHandler implements ContextCommandHandler<Player, SellToStore> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player customer, SellToStore command) {
        final Player owner = StoreDeals.ownerIfMayDeal(customer, command.ownerHandle());
        if (owner == null) {
            return;
        }
        final StoreList list = StoreLists.buyListOf(owner);
        final List<Line> lines =
                PrivateStores.kindOf(owner) == PrivateStoreType.BUY ? linesOf(command, list, customer) : null;
        if (lines == null) {
            StoreDeals.refuseAnOldList(customer, owner);
            return;
        }
        final Refusal refusal = StoreDeals.settle(lines, customer, owner, customer);
        if (refusal == null) {
            StoreDeals.finish(lines, list, customer, owner);
            StoreDeals.closeIfEmpty(owner, list);
            return;
        }
        switch (refusal) {
            case NOT_HELD ->
                customer.tell(ServerTextShown.builder(ServerText.STORE_OWNER_LACKS_ADENA)
                        .text(owner.getName())
                        .build());
            case NO_SLOTS, TOO_HEAVY ->
                customer.tell(ServerTextShown.builder(ServerText.STORE_OWNER_TOO_HEAVY)
                        .text(owner.getName())
                        .build());
            case ADENA_LIMIT ->
                customer.getPort().emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        }
        StoreDeals.refuse(customer, owner);
    }

    /** @return {@code null} when the store asks for less, at another price, or the customer cannot give the items */
    private static List<Line> linesOf(SellToStore command, StoreList list, Player customer) {
        final List<Line> lines = new ArrayList<>(command.rows().size());
        for (SellToStore.Row offered : command.rows()) {
            final StoreRow row = list.rowOfTemplate(offered.itemTemplateId());
            final Item item = StoreLists.sellableBy(customer, offered.itemHandle());
            if ((row == null)
                    || (row.price() != offered.price())
                    || (offered.count() < 1)
                    || (row.count() < offered.count())
                    || (item == null)
                    || (item.getCount() < offered.count())
                    || lines.stream().anyMatch(line -> line.row() == row)) {
                return null;
            }
            if (item.getId() != offered.itemTemplateId()) {
                log.warn("{} says that an item {} is an item {}", customer, item.getId(), offered.itemTemplateId());
                return null;
            }
            lines.add(new Line(row, item, offered.count()));
        }
        return lines;
    }
}
