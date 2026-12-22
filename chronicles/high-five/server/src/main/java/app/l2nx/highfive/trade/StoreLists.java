/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;

/** The two lists of a player. Both outlive the store: its owner finds them again in the window of the next one. */
public final class StoreLists {
    private static final ComponentKey<Lists> LISTS = ComponentKey.of(Lists.class);
    private static final ComponentKey<SeenList> SEEN_LIST = ComponentKey.of(SeenList.class);

    private StoreLists() {}

    public static StoreList sellListOf(Player owner) {
        return listsOf(owner).toSell();
    }

    public static StoreList buyListOf(Player owner) {
        return listsOf(owner).toBuy();
    }

    /** @return {@code false} when the owner may not sell this item, not so many of it, or not at this price */
    public static boolean offer(Player owner, int itemHandle, long count, long price) {
        final StoreList list = sellListOf(owner);
        final Item item = sellableBy(owner, itemHandle);
        if ((item == null)
                || (count < 1)
                || (count > item.getCount())
                || isAboveTheAdenaLimit(count, price)
                || (list.rowOfItem(itemHandle) != null)) {
            return false;
        }
        list.add(new StoreRow(itemHandle, item.getId(), count, price));
        return true;
    }

    /** @return {@code false} when nobody may sell such an item, not so many of it in one row, or not at this price */
    public static boolean ask(Player owner, int itemTemplateId, long count, long price) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemTemplateId);
        if ((template == null)
                || !template.isTradeable()
                || template.isQuestItem()
                || (count < 1)
                || (!template.isStackable() && (count > 1))
                || isAboveTheAdenaLimit(count, price)) {
            return false;
        }
        buyListOf(owner).add(new StoreRow(0, itemTemplateId, count, price));
        return true;
    }

    /**
     * Takes out of the list what the owner no longer has, however it was lost. What cannot be sold only for a while, since
     * it is in an enchant window for example, stays on the list.
     */
    public static void trimToInventory(Player owner) {
        sellListOf(owner).change(row -> {
            final Item item = owner.getInventory().getItemIncludingPending(row.itemHandle());
            return row.withCount((item == null) || !item.isTradeable() ? 0 : Math.min(row.count(), item.getCount()));
        });
    }

    /** The customer has the list of this owner before them, as it is now. */
    public static void shownTo(Player customer, Player owner) {
        SEEN_LIST.attach(customer, new SeenList(sellListOf(owner).getEdition()));
    }

    /** The owner has not filled the list anew since: handles and prices may be the same, and an item be worth less. */
    public static boolean isStillTheOneShownTo(Player customer, StoreList list) {
        final SeenList seen = SEEN_LIST.get(customer);
        return (seen != null) && (seen.edition() == list.getEdition());
    }

    private static boolean isAboveTheAdenaLimit(long count, long price) {
        return (PlayerConfig.MAX_ADENA / count) < price;
    }

    /** @return {@code null} when the player may not sell it now */
    public static Item sellableBy(Player player, int itemHandle) {
        final Item item = player.checkItemManipulation(itemHandle, 1, "sell");
        return (item != null)
                        && item.isAvailable(player, false, false)
                        && player.getInventory().canManipulateWithItemId(item.getId())
                ? item
                : null;
    }

    /** @return the first item of this template the customer can sell, {@code null} without one */
    public static Item firstToSell(Player customer, int itemTemplateId) {
        for (Item item : customer.getInventory().getAllItemsByItemId(itemTemplateId)) {
            if (sellableBy(customer, item.getObjectId()) != null) {
                return item;
            }
        }
        return null;
    }

    private static Lists listsOf(Player owner) {
        final Lists lists = LISTS.get(owner);
        if (lists != null) {
            return lists;
        }
        final Lists none = new Lists(new StoreList(), new StoreList());
        LISTS.attach(owner, none);
        return none;
    }

    private record Lists(StoreList toSell, StoreList toBuy) {}

    /** The list on sale a customer has seen last. */
    private record SeenList(Object edition) {}
}
