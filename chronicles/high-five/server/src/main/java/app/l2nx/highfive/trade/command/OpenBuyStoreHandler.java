/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreOpener;
import app.l2nx.highfive.trade.StoreRow;
import app.l2nx.highfive.trade.StoreWindows;
import app.l2nx.highfive.util.PacketLimit;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OpenBuyStoreHandler implements ContextCommandHandler<Player, OpenBuyStore> {
    private final StoreOpener opener;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player owner, OpenBuyStore command) {
        if (command.rows().isEmpty()) {
            PrivateStores.close(owner);
            owner.broadcastUserInfo();
            return;
        }
        final List<StoreRow> rows = opener.mayOpen(owner) ? rowsOf(owner, command) : null;
        if (rows == null) {
            // The window comes with the whole bag.
            if (owner.getClient().getFloodProtectors().admits(PacketLimit.INVENTORY)) {
                StoreWindows.showBuyEditor(owner);
            }
            owner.tell(ActionCancelled.INSTANCE);
            return;
        }
        StoreLists.buyListOf(owner).fill(rows);
        opener.open(owner, PrivateStoreType.BUY);
    }

    /** @return {@code null} when the list cannot stay as it is; the owner knows why */
    private static List<StoreRow> rowsOf(Player owner, OpenBuyStore command) {
        if (command.rows().size() > owner.getPrivateBuyStoreLimit()) {
            owner.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return null;
        }
        final List<StoreRow> rows = new ArrayList<>(command.rows().size());
        final IntSet listed = new IntOpenHashSet(command.rows().size());
        long cost = 0;
        for (OpenBuyStore.Row wanted : command.rows()) {
            final boolean tooDear = StoreLists.isAboveTheAdenaLimit(wanted.count(), wanted.price());
            cost += tooDear ? 0 : wanted.count() * wanted.price();
            if (tooDear || (cost > owner.getAdena())) {
                owner.tell(
                        MessageKey
                                .THE_PURCHASE_PRICE_IS_HIGHER_THAN_THE_AMOUNT_OF_MONEY_THAT_YOU_HAVE_AND_SO_YOU_CANNOT_OPEN_A_PERSONAL_STORE);
                return null;
            }
            final StoreRow row = StoreLists.rowToBuy(wanted.itemTemplateId(), wanted.count(), wanted.price());
            if ((row == null) || !listed.add(wanted.itemTemplateId())) {
                owner.tell(MessageKey.WRONG_ITEM_COUNT);
                return null;
            }
            rows.add(row);
        }
        return rows;
    }
}
