/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.multisell.Entry;
import app.l2nx.highfive.mechanics.multisell.Ingredient;
import app.l2nx.highfive.mechanics.multisell.PreparedListContainer;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.shop.MultisellWindows;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

/**
 * The Class MultiSellChoose.
 */
public class MultiSellChoose extends ClientPacket {
    private static final Comparator<Item> PLAIN_FIRST = Comparator.comparingInt(Item::getEnchantLevel)
            .thenComparing(Item::isAugmented)
            .thenComparing(Item::hasElementals);

    private int listId;
    private int entryId;
    private long amount;

    @SuppressWarnings("unused")
    private int unk1;

    @SuppressWarnings("unused")
    private int unk2;

    @SuppressWarnings("unused")
    private int unk3;

    @SuppressWarnings("unused")
    private int unk4;

    @SuppressWarnings("unused")
    private int unk5;

    @SuppressWarnings("unused")
    private int unk6;

    @SuppressWarnings("unused")
    private int unk7;

    @SuppressWarnings("unused")
    private int unk8;

    @SuppressWarnings("unused")
    private int unk9;

    @SuppressWarnings("unused")
    private int unk10;

    @SuppressWarnings("unused")
    private int unk11;

    @Override
    protected void readImpl() {
        listId = readInt();
        entryId = readInt();
        amount = readLong();
        unk1 = readShort();
        unk2 = readInt();
        unk3 = readInt();
        unk4 = readShort(); // elemental attributes
        unk5 = readShort(); // elemental attributes
        unk6 = readShort(); // elemental attributes
        unk7 = readShort(); // elemental attributes
        unk8 = readShort(); // elemental attributes
        unk9 = readShort(); // elemental attributes
        unk10 = readShort(); // elemental attributes
        unk11 = readShort(); // elemental attributes
    }

    @Override
    protected void runImpl() {
        WorldPartition.writeBehind().move(this::choose);
    }

    private void choose() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // Fame and PC cafe points are the character's own state, which no container change brings into the move.
        ItemHolding.link(player.getItemHolding(), null);

        // Ignore the flood click only, the open list must stay valid for the next exchange.
        if (!getClient().getFloodProtectors().canUseMultiSell()) {
            return;
        }

        if (player.isAlikeDead()) {
            return;
        }

        if ((amount < 1) || (amount > GeneralConfig.MULTISELL_AMOUNT_LIMIT)) {
            MultisellWindows.close(player);
            return;
        }

        final PreparedListContainer list = MultisellWindows.listOf(player);
        if ((list == null) || (list.getListId() != listId)) {
            MultisellWindows.close(player);
            return;
        }

        // A list no NPC offers was opened from the community board.
        if ((list.getNpcObjectId() == 0) && !BoardAccess.admitsDeal(player)) {
            return;
        }

        final Npc npc = MultisellWindows.npcOf(player);
        if (!list.isNpcAllowed(-1)) {
            if ((npc == null) //
                    || !list.isNpcAllowed(npc.getId()) //
                    || (player.getInstanceId() != npc.getInstanceId()) //
                    || !player.isInsideRadius3D(npc, Npc.INTERACTION_DISTANCE)) {
                if (player.isGM()) {
                    player.sendMessage("Multisell " + listId
                            + " is restricted. Under current conditions cannot be used. Only GMs are allowed"
                            + " to use it.");
                } else {
                    MultisellWindows.close(player);
                    return;
                }
            }
        }

        for (Entry entry : list.getEntries()) {
            if (entry.getEntryId() == entryId) {
                exchange(player, list, entry, npc);
                return;
            }
        }
    }

    private void exchange(Player player, PreparedListContainer list, Entry entry, Npc npc) {
        if (!entry.isStackable() && (amount > 1)) {
            warn(
                    "Character: {} is trying to set amount > 1 on non-stackable multisell, id:{}:{}",
                    player.getName(),
                    listId,
                    entryId);
            MultisellWindows.close(player);
            return;
        }

        if (hasLostTheShownItem(player, entry)) {
            player.tell(ServerText.STORE_HAS_CHANGED);
            MultisellWindows.close(player);
            return;
        }

        for (Ingredient product : entry.getProducts()) {
            if (!MultisellData.hasRoomForSpecialProduct(product.getItemId(), player)) {
                return;
            }
        }

        final Reference2LongMap<Item> taken = new Reference2LongLinkedOpenHashMap<>();
        for (Ingredient ingredient : entry.getIngredients()) {
            if (!take(player, list, entry, ingredient, taken)) {
                return;
            }
        }

        final PlayerInventory inventory = player.getInventory();
        final List<Transfer> deal = new ArrayList<>();
        taken.reference2LongEntrySet()
                .forEach(item -> deal.add(Transfer.of(item.getKey(), item.getLongValue(), inventory, null)));
        for (Ingredient product : entry.getProducts()) {
            if (product.getItemId() > 0) {
                deal.add(Transfer.give(
                        product.getItemId(),
                        product.getItemCount() * amount,
                        inventory,
                        enchantLikeThePrice(list, product, taken.keySet())));
            }
        }

        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.BUY, deal, player, player.getTarget());
        if (refusal != null) {
            player.getPort().emit(MessageShown.of(refusal.message()));
            return;
        }

        for (Ingredient ingredient : entry.getIngredients()) {
            if (ingredient.getItemId() < 0) {
                MultisellData.takeSpecialIngredient(ingredient.getItemId(), ingredient.getItemCount() * amount, player);
            }
        }
        taken.reference2LongEntrySet()
                .forEach(item -> player.getPort().emit(Items.lost(item.getKey().getId(), item.getLongValue())));
        for (Ingredient product : entry.getProducts()) {
            if (product.getItemId() < 0) {
                MultisellData.giveSpecialProduct(product.getItemId(), product.getItemCount() * amount, player);
            } else {
                tellEarned(player, list, product);
            }
        }

        inventory.show(false);
        if ((npc != null) && (entry.getTaxAmount() > 0)) {
            npc.getCastle().depositTax(entry.getTaxAmount() * amount);
        }
    }

    /** Another item may be of the same enchant, but not of the same augmentation and attributes. */
    private static boolean hasLostTheShownItem(Player player, Entry entry) {
        if (entry.getShownItemHandle() == 0) {
            return false;
        }
        final Item shown = player.getInventory().getItemByObjectId(entry.getShownItemHandle());
        return (shown == null)
                || shown.isEquipped()
                || entry.getIngredients().stream()
                        .noneMatch(price -> (price.getItemId() == shown.getId())
                                && (price.getEnchantLevel() == shown.getEnchantLevel()));
    }

    /**
     * Plans one ingredient into {@code taken}: the item the entry shows, then the plainest first, of the
     * enchant the list shows when it keeps the enchant; nothing the player wears.
     *
     * @return whether the player has it; if not they read what is missing
     */
    private boolean take(
            Player player,
            PreparedListContainer list,
            Entry entry,
            Ingredient ingredient,
            Reference2LongMap<Item> taken) {
        final int id = ingredient.getItemId();
        // An entry may name an ingredient twice, two swords for a dual one.
        final long all = entry.getIngredients().stream()
                .filter(another ->
                        (another.getItemId() == id) && (another.getEnchantLevel() == ingredient.getEnchantLevel()))
                .mapToLong(Ingredient::getItemCount)
                .sum();
        if ((all * amount) > Integer.MAX_VALUE) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            return false;
        }

        if (id < 0) {
            return MultisellData.hasSpecialIngredient(id, all * amount, player);
        }

        final boolean spent = PlayerConfig.ALT_BLACKSMITH_USE_RECIPES || !ingredient.getMaintainIngredient();
        final List<Item> held = new ArrayList<>(
                keepsEnchant(list, ingredient)
                        ? player.getInventory().getAllItemsByItemId(id, ingredient.getEnchantLevel(), false)
                        : player.getInventory().getAllItemsByItemId(id, false));
        final int shown = entry.getShownItemHandle();
        held.sort(Comparator.<Item, Boolean>comparing(item -> item.getObjectId() != shown)
                .thenComparing(PLAIN_FIRST));
        long missing = spent ? ingredient.getItemCount() * amount : ingredient.getItemCount();
        for (Item item : held) {
            final long part = Math.min(missing, item.getCount() - taken.getLong(item));
            if ((part > 0) && spent) {
                taken.mergeLong(item, part, Long::sum);
            }
            missing -= part;
        }

        if (missing > 0) {
            final MessageShownBuilder sm = MessageShown.builder(MessageKey.S2_UNIT_S_OF_THE_ITEM_S1_IS_ARE_REQUIRED);
            sm.item(id);
            sm.number(spent ? all * amount : all);
            player.tell(sm.build());
        }
        return missing <= 0;
    }

    private static boolean keepsEnchant(PreparedListContainer list, Ingredient ingredient) {
        return list.getMaintainEnchantment() || (ingredient.getEnchantLevel() > 0);
    }

    /** The enchant the list shows, and when it keeps the enchant also the augmentation and attributes of the price. */
    private static Consumer<Item> enchantLikeThePrice(
            PreparedListContainer list, Ingredient product, Collection<Item> taken) {
        if (!keepsEnchant(list, product)) {
            return null;
        }

        final List<Integer> augmentations = new ArrayList<>();
        final List<Elementals> attributes = new ArrayList<>();
        for (Item item : list.getMaintainEnchantment() ? taken : List.<Item>of()) {
            if (item.isAugmented()) {
                augmentations.add(item.getAugmentation().getAugmentationId());
            }
            if (item.hasElementals()) {
                attributes.clear();
                attributes.addAll(List.of(item.getElementals()));
            }
        }
        final Iterator<Integer> augmentation = augmentations.iterator();
        return made -> {
            if (augmentation.hasNext()) {
                made.setAugmentation(new Augmentation(augmentation.next()));
            }
            attributes.forEach(attribute -> made.setElementAttr(attribute.getElement(), attribute.getValue()));
            made.setEnchantLevel(product.getEnchantLevel());
        };
    }

    private void tellEarned(Player player, PreparedListContainer list, Ingredient product) {
        final long count = product.getItemCount() * amount;
        if ((count > 1) || !list.getMaintainEnchantment() || (product.getEnchantLevel() == 0)) {
            player.getPort().emit(Items.earned(product.getItemId(), count));
            return;
        }

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.ACQUIRED_S1_S2);
        sm.number(product.getEnchantLevel());
        sm.item(product.getItemId());
        player.tell(sm.build());
    }
}
