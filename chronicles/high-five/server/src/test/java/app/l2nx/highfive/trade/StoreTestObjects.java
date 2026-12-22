/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;

/** Fills the lists of a store without the checks of its owner's window. */
public final class StoreTestObjects {
    private StoreTestObjects() {}

    public static void putOnSale(Player owner, Item item, long count, long price) {
        StoreLists.sellListOf(owner).add(new StoreRow(item.getObjectId(), item.getId(), count, price));
    }

    public static void askFor(Player owner, int itemTemplateId, long count, long price) {
        StoreLists.buyListOf(owner).add(new StoreRow(0, itemTemplateId, count, price));
    }
}
