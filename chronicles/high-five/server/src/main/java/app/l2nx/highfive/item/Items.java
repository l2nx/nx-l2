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
package app.l2nx.highfive.item;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * What a script does with the items of a player, who reads what they got and what they lost. Three ways to give, by the
 * rates of the server: {@link #give} counts as written, only quest items follow their rate; {@link #collect} is for what a
 * monster drops into a quest; {@link #reward} is for the payment at its end.
 */
@Component
public class Items {
    private static final String ITEM_FOUND = "ItemSound.quest_itemget";
    private static final String ALL_FOUND = "ItemSound.quest_middle";
    private static final int ANY_ENCHANT = -1;
    private static final int EVERYTHING = -1;

    public static ItemHolder adena(long count) {
        return new ItemHolder(Inventory.ADENA_ID, count);
    }

    public static ItemHolder item(int itemId, long count) {
        return new ItemHolder(itemId, count);
    }

    public long count(Player player, int itemId) {
        return player.getInventory().getInventoryItemCount(itemId, ANY_ENCHANT);
    }

    public boolean has(Player player, int itemId) {
        return player.getInventory().getItemByItemId(itemId) != null;
    }

    /**
     * For what an item tells of itself, as its enchant level.
     *
     * @return the first of several, {@code null} when the player has none
     */
    public Item find(Player player, int itemId) {
        return player.getInventory().getItemByItemId(itemId);
    }

    public boolean hasAll(Player player, int... itemIds) {
        for (int itemId : itemIds) {
            if (!has(player, itemId)) {
                return false;
            }
        }
        return itemIds.length > 0;
    }

    /** In the inventory, the warehouse or with the servitor. What waits in the mail only {@code WorldMail} knows. */
    public boolean owns(Player player, int itemId) {
        if (has(player, itemId) || (player.getWarehouse().getItemByItemId(itemId) != null)) {
            return true;
        }
        final Inventory carried = player.hasSummon() ? player.getSummon().getInventory() : null;
        return (carried != null) && (carried.getItemByItemId(itemId) != null);
    }

    /**
     * As many as written: what an NPC hands over, a key, a mark.
     *
     * @return the item it went into, {@code null} when nothing was given
     */
    public Item give(Player player, int itemId, long count) {
        return ItemData.getInstance().getTemplate(itemId) == null
                ? null
                : grant(ItemProcessType.QUEST, player, itemId, count, player.getTarget());
    }

    /**
     * One with this attribute in it.
     *
     * @return the item, {@code null} when nothing was given
     */
    public Item give(Player player, int itemId, Elementals attribute) {
        final Item item = give(player, itemId, 1);
        if (item != null) {
            item.setElementAttr(attribute.getElement(), attribute.getValue());
        }
        return item;
    }

    /**
     * One with this enchant level on it.
     *
     * @return the item, {@code null} when nothing was given
     */
    public Item giveEnchanted(Player player, int itemId, int enchantLevel) {
        final Item item = give(player, itemId, 1);
        if (item != null) {
            // The player sees the bag at the end of the pass.
            item.setEnchantLevel(enchantLevel);
        }
        return item;
    }

    /**
     * What a monster drops for a quest: of a quest item as many as its rate makes of the count.
     *
     * @return the item it went into, {@code null} when nothing was given
     */
    public Item collect(Player player, int itemId, long count) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
        // Of nothing left by a rate below 1 the player hears nothing.
        return template == null ? null : give(player, itemId, atRate(template, count));
    }

    /** Gives with the sound of a quest item found. */
    public void giveQuestItem(Player player, int itemId, long count) {
        give(player, itemId, count);
        player.getPort().emit(new SoundPlayed(ITEM_FOUND));
    }

    /** The payment for a quest, with the rate of its kind: adena, potions, scrolls, recipes, materials or the rest. */
    public void reward(Player player, int itemId, long count) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
        if (template != null) {
            grant(ItemProcessType.QUEST, player, itemId, atRewardRate(template, count), player.getTarget());
        }
    }

    public void rewardAdena(Player player, long count) {
        reward(player, Inventory.ADENA_ID, count);
    }

    /**
     * Gives a reward, which is never refused, and the player reads what they got.
     *
     * @return the item that holds it, {@code null} for a count of 0 and for an item that does not exist
     */
    public static Item grant(ItemProcessType process, Player player, int itemTemplateId, long count, Object reference) {
        final boolean adena = itemTemplateId == Inventory.ADENA_ID;
        final long given = adena ? Math.min(count, player.getInventory().adenaRoom()) : count;
        final Item item = ItemTransfers.give(process, player, itemTemplateId, count, reference);
        if ((item != null) && (given > 0)) {
            player.getPort().emit(earned(itemTemplateId, given));
        }

        if (given < count) {
            if (given == 0) {
                player.getPort()
                        .emit(MessageShown.of(
                                MessageKey.YOU_HAVE_FAILED_TO_EARN_S1_ADENA, new MessageParam.Numeric(count)));
            }
            player.getPort().emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        } else if ((item != null) && !adena && tookTheLastSlot(player, item, count)) {
            player.getPort().emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
        }
        return item;
    }

    // What joins a stack takes no slot.
    private static boolean tookTheLastSlot(Player player, Item item, long count) {
        return (!item.isStackable() || (item.getCount() == count))
                && !player.getInventory().validateCapacity(1, item.isQuestItem());
    }

    public static MessageShown earned(int itemId, long count) {
        final MessageParam number = new MessageParam.Numeric(count);
        if (itemId == Inventory.ADENA_ID) {
            return MessageShown.of(MessageKey.ADENA_EARNED, number);
        }
        final MessageParam item = new MessageParam.ItemTemplate(itemId);
        return count > 1
                ? MessageShown.of(MessageKey.ITEMS_EARNED, item, number)
                : MessageShown.of(MessageKey.ITEM_EARNED, item);
    }

    private static long atRate(ItemTemplate template, long count) {
        final double rate = questItemRate(template);
        return (long) ((count * rate) + luckFor(rate, count));
    }

    /** Only for quest items: what a hunt gives to sell or to use comes as written. */
    private static double questItemRate(ItemTemplate template) {
        return template.isQuestItem() ? GameSettings.RATES.get().quest().itemDrop() : 1;
    }

    /**
     * What a rate leaves of an item is the chance of one more: with a rate of 0.5 one trophy comes in two kills, not none.
     *
     * @return to add before the fraction is cut off; 0 without a roll where the rate leaves none
     */
    private static double luckFor(double rate, long... counts) {
        return Arrays.stream(counts).mapToDouble(count -> count * rate).allMatch(amount -> amount == Math.rint(amount))
                ? 0
                : ClockBridge.random().nextDouble();
    }

    /** As many as {@link #reward} gives, for an exchange that pays a reward. */
    public static ItemHolder rewardItem(int itemId, long count) {
        return item(itemId, atRewardRate(ItemData.getInstance().getTemplate(itemId), count));
    }

    private static long atRewardRate(ItemTemplate template, long count) {
        final RatesSettings.Quest quest = GameSettings.RATES.get().quest();
        if (template.getId() == Inventory.ADENA_ID) {
            return (long) (count * quest.adena());
        }
        if (!quest.byKind()) {
            return (long) (count * quest.reward());
        }
        if (!(template instanceof EtcItem goods)) {
            return count;
        }
        return (long) (count
                * switch (goods.getItemType()) {
                    case POTION -> quest.potion();
                    case SCRL_ENCHANT_WP, SCRL_ENCHANT_AM, SCROLL -> quest.scroll();
                    case RECIPE -> quest.recipe();
                    case MATERIAL -> quest.material();
                    default -> quest.reward();
                });
    }

    /**
     * For the trophies of a hunt: quest items with their rate, more from a champion, never above the limit. As a reward they are never
     * refused, however full or heavy the bag is.
     *
     * @return whether the player has as many as the limit now; {@code false} while some are missing, though one was given
     */
    public boolean collect(Player player, Npc from, int itemId, int count, int limit) {
        return collect(player, from, itemId, count, limit, 1);
    }

    /**
     * @param limit 0 for none
     * @param chance 1 for always; a champion raises it
     */
    public boolean collect(Player player, Npc from, int itemId, int count, int limit, double chance) {
        return collect(player, from, itemId, count, count, limit, chance, true);
    }

    /**
     * As {@link #collect(Player, Npc, int, int, int, double)}, where the quest wants several kinds, each up to a limit of its own: only the last of them all sounds
     * like the end of the hunt.
     *
     * @param complete whether the player has all kinds
     * @return whether the player has them now
     */
    public boolean collectUntil(
            Player player, Npc from, int itemId, int count, int limit, double chance, Predicate<Player> complete) {
        final long held = count(player, itemId);
        collect(player, from, itemId, count, count, limit, chance, false);
        final boolean all = complete.test(player);
        if (count(player, itemId) > held) {
            player.getPort().emit(new SoundPlayed(all ? ALL_FOUND : ITEM_FOUND));
        }
        return all;
    }

    /**
     * @param from {@code null} when no NPC gives it
     * @param limit 0 for none
     * @param chance 1 for always; a champion raises it
     * @return as {@link #collect(Player, Npc, int, int, int)}; without a limit, whether something was given
     */
    public boolean collect(
            Player player, Npc from, int itemId, long min, long max, long limit, double chance, boolean withSound) {
        final long held = count(player, itemId);
        if ((limit > 0) && (held >= limit)) {
            return true;
        }

        final ItemTemplate template = ItemData.getInstance().getTemplate(itemId);
        if (template == null) {
            return false;
        }

        final double rate = questItemRate(template);
        // One for both ends, or the least could pass the most.
        final double luck = luckFor(rate, min, max);
        long least = (long) ((min * rate) + luck);
        long most = (long) ((max * rate) + luck);
        double likely = chance;
        if ((from != null) && GameSettings.CHAMPION.get().enabled() && from.isChampion()) {
            final boolean money = (itemId == Inventory.ADENA_ID) || (itemId == Inventory.ANCIENT_ADENA_ID);
            final float amount = money
                    ? GameSettings.CHAMPION.get().rewards().adenaAmount()
                    : GameSettings.CHAMPION.get().rewards().dropAmount();
            least = (long) (least * amount);
            most = (long) (most * amount);
            likely *= money
                    ? GameSettings.CHAMPION.get().rewards().adenaChance()
                    : GameSettings.CHAMPION.get().rewards().dropChance();
        }

        final RandomGenerator random = ClockBridge.random();
        final long found = least >= most ? least : random.nextLong(least, most == Long.MAX_VALUE ? most : most + 1);
        if ((likely < random.nextDouble()) || (found <= 0)) {
            return false;
        }

        final long given = limit > 0 ? Math.min(found, limit - held) : found;
        if (grant(ItemProcessType.QUEST, player, itemId, given, from) == null) {
            return false;
        }

        final boolean reached = (held + given) == limit;
        if (withSound) {
            player.getPort().emit(new SoundPlayed(reached ? ALL_FOUND : ITEM_FOUND));
        }
        return reached || (limit <= 0);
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
        return take(player, List.of(new ItemHolder(itemId, count)));
    }

    /**
     * Takes the whole list or nothing, also when it names a kind twice. What the player wears goes last.
     *
     * @return whether it was taken
     */
    public boolean take(Player player, List<ItemHolder> items) {
        final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
        for (ItemHolder item : items) {
            if (player.getInventory().planTake(item.getId(), item.getCount(), true, plan) > 0) {
                return false;
            }
        }
        plan.forEach((item, count) -> take(player, item, count));
        return true;
    }

    /** Takes this one and no other of its kind, off the player when they wear it. */
    public void take(Player player, Item item) {
        take(player, item, item.getCount());
    }

    /** Takes every item of these kinds the player has; none is fine. */
    public void takeAll(Player player, int... itemIds) {
        for (int itemId : itemIds) {
            take(player, List.of(new ItemHolder(itemId, EVERYTHING)));
        }
    }

    private static void take(Player player, Item item, long count) {
        if (!charge(ItemProcessType.QUEST, player, item, count, player)) {
            throw new IllegalStateException("The inventory refused a planned take of " + item);
        }
    }

    /** As the player does by a double click with Ctrl held: the first of several, nothing without one or when it does nothing. */
    public void use(Player player, int itemId) {
        final Item item = find(player, itemId);
        if (item == null) {
            return;
        }
        final IItemHandler handler = ItemHandler.getInstance().getHandler(item.getEtcItem());
        if (handler != null) {
            handler.onItemUse(player, item, true);
        }
    }

    /** How an exchange has ended. */
    public enum Exchanged {
        DONE,
        /** Nothing was said: what the player sees is up to the script. */
        NOT_ENOUGH,
        /** The player has read why: no slot, too heavy, too much adena. */
        REFUSED;

        public boolean isDone() {
            return this == DONE;
        }
    }

    /** @param itemId empty when nothing was drawn, or nothing has happened */
    public record Draw(Exchanged outcome, OptionalInt itemId) {}

    public Exchanged exchange(Player player, ItemHolder cost, ItemHolder... goods) {
        return exchange(player, List.of(cost), List.of(goods));
    }

    /** Gives the goods for the whole cost, or does nothing. The slots and the weight of what is paid count as free. */
    public Exchanged exchange(Player player, List<ItemHolder> cost, List<ItemHolder> goods) {
        final List<Transfer> deal = dealOf(player, cost, goods);
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.QUEST, deal, player, player.getTarget());
        if (refusal == null) {
            tell(player, deal);
        }
        return outcomeOf(player, refusal);
    }

    /**
     * As {@link #exchange}, for one that chance picks. Every possible one has to fit before one is drawn: a refusal after the draw would let
     * the player try again for nothing until the best one comes.
     *
     * @param draw the id of one of the possible items, empty for a loss that is paid all the same; asked at most once
     */
    public Draw exchangeForOneOf(
            Player player, List<ItemHolder> cost, Collection<Integer> possible, Supplier<OptionalInt> draw) {
        final List<ItemHolder> lots =
                possible.stream().map(itemId -> item(itemId, 1)).toList();
        final Refusal refusal = refusalOfAny(player, cost, lots);
        if (refusal != null) {
            return new Draw(outcomeOf(player, refusal), OptionalInt.empty());
        }
        final OptionalInt drawn = draw.get();
        if (drawn.isPresent() && !possible.contains(drawn.getAsInt())) {
            throw new IllegalArgumentException("Drawn is " + drawn.getAsInt() + ", which is none of " + possible);
        }
        final List<ItemHolder> goods = drawn.isPresent() ? List.of(item(drawn.getAsInt(), 1)) : List.of();
        return new Draw(exchange(player, cost, goods), drawn);
    }

    /** As {@link #exchangeForOneOf}, for a lot of several of a kind; something is always drawn. */
    public Exchanged exchangeForOneLotOf(
            Player player, List<ItemHolder> cost, Collection<ItemHolder> possible, Supplier<ItemHolder> draw) {
        final Refusal refusal = refusalOfAny(player, cost, possible);
        return refusal == null ? exchange(player, cost, List.of(draw.get())) : outcomeOf(player, refusal);
    }

    private static @Nullable Refusal refusalOfAny(
            Player player, List<ItemHolder> cost, Collection<ItemHolder> possible) {
        for (ItemHolder lot : possible) {
            final Refusal refusal = ItemTransfers.refusalOf(dealOf(player, cost, List.of(lot)));
            if (refusal != null) {
                return refusal;
            }
        }
        return null;
    }

    private static List<Transfer> dealOf(Player player, List<ItemHolder> cost, List<ItemHolder> goods) {
        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>(cost.size() + goods.size());
        cost.forEach(item -> deal.add(Transfer.take(item.getId(), item.getCount(), inventory)));
        goods.forEach(item -> deal.add(Transfer.give(item.getId(), item.getCount(), inventory)));
        return deal;
    }

    private static Exchanged outcomeOf(Player player, @Nullable Refusal refusal) {
        if (refusal == null) {
            return Exchanged.DONE;
        }
        if (refusal == Refusal.NOT_HELD) {
            return Exchanged.NOT_ENOUGH;
        }
        player.getPort().emit(MessageShown.of(refusal.message()));
        return Exchanged.REFUSED;
    }

    /**
     * Takes what something costs, all of it or nothing, and the player reads which.
     *
     * @return whether it was paid
     */
    public static boolean charge(
            ItemProcessType process, Player player, int itemTemplateId, long count, Object reference) {
        return tellPaid(
                player, itemTemplateId, count, ItemTransfers.take(process, player, itemTemplateId, count, reference));
    }

    public static boolean charge(ItemProcessType process, Player player, Item item, long count, Object reference) {
        return tellPaid(player, item.getId(), count, ItemTransfers.take(process, player, item, count, reference));
    }

    /**
     * Takes a price of several things, all of them or nothing. What the player reads when something is missing is up to
     * the caller.
     */
    public static boolean chargeAll(
            ItemProcessType process, Player player, Collection<ItemHolder> price, Object reference) {
        final List<Transfer> deal = new ArrayList<>(price.size());
        for (ItemHolder part : price) {
            if (part.getCount() != 0) {
                deal.add(Transfer.take(part.getId(), part.getCount(), player.getInventory()));
            }
        }

        if (ItemTransfers.transfer(process, deal, player, reference) != null) {
            return false;
        }
        tell(player, deal);
        return true;
    }

    private static boolean tellPaid(Player player, int itemTemplateId, long count, boolean paid) {
        if (!paid) {
            player.tell(
                    itemTemplateId == Inventory.ADENA_ID
                            ? MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA
                            : Refusal.NOT_HELD.message());
        } else if (count > 0) {
            player.tell(lost(itemTemplateId, count));
        }
        return paid;
    }

    /** What the player reads after a deal: what they lost and what they got. */
    public static void tell(Player player, List<Transfer> deal) {
        for (Transfer transfer : deal) {
            if (transfer.from() == player.getInventory()) {
                player.getPort().emit(lost(transfer.itemTemplateId(), transfer.count()));
            }
            if (transfer.to() == player.getInventory()) {
                player.getPort().emit(earned(transfer.itemTemplateId(), transfer.count()));
            }
        }
    }

    public static MessageShown lost(int itemId, long count) {
        final MessageParam number = new MessageParam.Numeric(count);
        if (itemId == Inventory.ADENA_ID) {
            return MessageShown.of(MessageKey.S1_ADENA_DISAPPEARED, number);
        }
        final MessageParam item = new MessageParam.ItemTemplate(itemId);
        return count > 1
                ? MessageShown.of(MessageKey.S2_S1_HAS_DISAPPEARED, item, number)
                : MessageShown.of(MessageKey.S1_HAS_DISAPPEARED, item);
    }
}
