/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestSound;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class Items {
    public static ItemHolder adena(long count) {
        return new ItemHolder(Inventory.ADENA_ID, count);
    }

    public static ItemHolder item(int itemId, long count) {
        return new ItemHolder(itemId, count);
    }

    public long count(Player player, int itemId) {
        return Quest.getQuestItemsCount(player, itemId);
    }

    public boolean has(Player player, int itemId) {
        return player.getInventory().getItemByItemId(itemId) != null;
    }

    public boolean hasAll(Player player, int... itemIds) {
        return Quest.hasQuestItems(player, itemIds);
    }

    /** In the inventory, the warehouse or with the servitor. What waits in the mail only {@code WorldMail} knows. */
    public boolean owns(Player player, int itemId) {
        return Quest.holdsAtLeastOneItem(player, itemId);
    }

    public void give(Player player, int itemId, long count) {
        Quest.giveItems(player, itemId, count);
    }

    /** Gives with the sound of a quest item found. */
    public void giveQuestItem(Player player, int itemId, long count) {
        Quest.giveItems(player, itemId, count);
        Quest.playSound(player, QuestSound.ITEMSOUND_QUEST_ITEMGET);
    }

    /**
     * For the trophies of a hunt: with the rates of quest items, more from a champion, never above the limit.
     *
     * @return whether the player has as many as the limit now
     */
    public boolean collect(Player player, Npc from, int itemId, int count, int limit) {
        return Quest.giveItemRandomly(player, from, itemId, count, limit, 1, true);
    }

    /**
     * Takes all of it or nothing.
     *
     * @return whether it was taken
     */
    public boolean take(Player player, int itemId, long count) {
        if (count <= 0) {
            throw new IllegalArgumentException("A take of " + count + " of the item " + itemId);
        }
        return Quest.takeItems(player, itemId, count);
    }

    /** Takes this one and no other of its kind, off the player when they wear it. */
    public void take(Player player, Item item) {
        Quest.takeItem(player, item);
    }

    /** Takes every item of these kinds the player has. */
    public void takeAll(Player player, int... itemIds) {
        for (int itemId : itemIds) {
            Quest.takeItems(player, itemId, -1);
        }
    }

    /**
     * Gives the goods when the whole cost was taken, and nothing otherwise.
     *
     * @return whether the player could pay
     */
    public boolean exchange(Player player, ItemHolder cost, ItemHolder... goods) {
        return exchange(player, cost, List.of(goods));
    }

    public boolean exchange(Player player, ItemHolder cost, List<ItemHolder> goods) {
        if (!take(player, cost.getId(), cost.getCount())) {
            return false;
        }

        goods.forEach(item -> give(player, item.getId(), item.getCount()));
        return true;
    }
}
