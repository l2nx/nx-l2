/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreList;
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
class OpenSellStoreHandler implements ContextCommandHandler<Player, OpenSellStore> {
    private final StoreOpener opener;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player owner, OpenSellStore command) {
        if (command.rows().isEmpty()) {
            owner.tell(MessageKey.WRONG_ITEM_COUNT);
            PrivateStores.close(owner);
            owner.broadcastUserInfo();
            return;
        }
        final List<StoreRow> rows = opener.mayOpen(owner) ? rowsOf(owner, command) : null;
        if (rows == null) {
            // The window comes with the whole bag.
            if (owner.getClient().getFloodProtectors().admits(PacketLimit.INVENTORY)) {
                StoreWindows.showSellEditor(owner, command.soldAsAWhole());
            }
            owner.tell(ActionCancelled.INSTANCE);
            return;
        }
        final StoreList list = StoreLists.sellListOf(owner);
        list.fill(rows);
        list.setSoldAsAWhole(command.soldAsAWhole());
        opener.open(owner, command.soldAsAWhole() ? PrivateStoreType.PACKAGE_SELL : PrivateStoreType.SELL);
    }

    /** @return {@code null} when the list cannot stay as it is; the owner knows why */
    private static List<StoreRow> rowsOf(Player owner, OpenSellStore command) {
        if (command.rows().size() > owner.getPrivateSellStoreLimit()) {
            owner.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return null;
        }
        final List<StoreRow> rows = new ArrayList<>(command.rows().size());
        final IntSet listed = new IntOpenHashSet(command.rows().size());
        long adena = owner.getAdena();
        for (OpenSellStore.Row wanted : command.rows()) {
            final boolean tooDear = StoreLists.isAboveTheAdenaLimit(wanted.count(), wanted.price());
            adena += tooDear ? 0 : wanted.count() * wanted.price();
            if (tooDear || (adena > GameSettings.ITEM.get().maxAdena())) {
                owner.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
                return null;
            }
            final StoreRow row = StoreLists.rowToSell(owner, wanted.itemHandle(), wanted.count(), wanted.price());
            if ((row == null) || !listed.add(wanted.itemHandle())) {
                owner.tell(MessageKey.WRONG_ITEM_COUNT);
                return null;
            }
            rows.add(row);
        }
        return rows;
    }
}
