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
package app.l2nx.highfive.recipe;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.recipe.view.CraftShown;
import app.l2nx.highfive.recipe.view.WorkshopCraftShown;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.ArrayList;
import java.util.List;

/** One piece: the materials and the price of the customer, the MP of the master, one draw. */
final class Craft {
    private final RecipeList recipe;
    private final Player master;
    private final Player customer;
    /** {@code null} for a master who is its own customer. */
    private final WorkshopOffer offer;

    Craft(RecipeList recipe, Player crafter) {
        this(recipe, crafter, crafter, null);
    }

    Craft(RecipeList recipe, Player master, Player customer, WorkshopOffer offer) {
        this.recipe = recipe;
        this.master = master;
        this.customer = customer;
        this.offer = offer;
    }

    /** @return {@code false} for a refusal */
    boolean make() {
        final List<Transfer> deal = mayCraft() ? deal() : null;
        if (deal == null) {
            answer(false);
            return false;
        }
        master.reduceCurrentMp(recipe.getMpCost());
        final boolean succeeded = ClockBridge.random().nextInt(100) < recipe.getSuccessRate();
        final ItemHolder product = isRareDrawn() ? rareProduct() : ordinaryProduct();
        if (ItemTransfers.transfer(ItemProcessType.CRAFT, succeeded ? with(deal, product) : deal, customer, master)
                != null) {
            answer(false);
            throw new IllegalStateException("The craft of " + recipe.getId() + " was refused after the draw");
        }
        for (RecipeHolder material : recipe.getRecipes()) {
            customer.getPort().emit(Items.lost(material.itemId(), material.quantity()));
        }
        if (succeeded) {
            tellCreated(product);
        } else {
            tellFailed();
        }
        // Before the answer: the window of the client counts the materials it shows in the inventory.
        customer.getInventory().tellNow();
        answer(succeeded);
        return true;
    }

    private boolean mayCraft() {
        if (!GameSettings.CRAFTING.get().enabled()) {
            customer.tell(ServerText.CRAFT_DISABLED);
            return false;
        }
        if (isBusy(master)
                || isBusy(customer)
                || (recipe.getRecipes().length == 0)
                || !RecipeBooks.hasSkillFor(master, recipe)) {
            customer.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return true;
    }

    private static boolean isBusy(Player player) {
        return player.isAlikeDead() || Exchanges.isOpen(player);
    }

    /** @return the materials and the price, without a product; {@code null} once the customer knows what is missing */
    private List<Transfer> deal() {
        final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
        for (RecipeHolder material : recipe.getRecipes()) {
            // Only unequipped free items.
            final long missing = customer.getInventory().planTake(material.itemId(), material.quantity(), false, plan);
            if (missing > 0) {
                customer.tell(MessageShown.builder(MessageKey.YOU_ARE_MISSING_S2_S1_REQUIRED_TO_CREATE_THAT)
                        .item(material.itemId())
                        .number(missing)
                        .build());
                return null;
            }
        }
        final List<Transfer> deal = new ArrayList<>(plan.size() + 2);
        plan.reference2LongEntrySet()
                .forEach(item ->
                        deal.add(Transfer.of(item.getKey(), item.getLongValue(), customer.getInventory(), null)));
        if ((offer != null) && (offer.price() > 0)) {
            deal.add(Transfer.move(Inventory.ADENA_ID, offer.price(), customer.getInventory(), master.getInventory()));
        }
        final Refusal refusal = refusalOf(deal);
        if (refusal != null) {
            tell(refusal);
            return null;
        }
        if (master.getCurrentMp() < recipe.getMpCost()) {
            customer.tell(MessageKey.NOT_ENOUGH_MP);
            return null;
        }
        return deal;
    }

    private List<Transfer> with(List<Transfer> deal, ItemHolder product) {
        final List<Transfer> all = new ArrayList<>(deal);
        all.add(Transfer.give(product.getId(), product.getCount(), customer.getInventory()));
        return all;
    }

    /** Of the craft with either product, so that a refusal tells nothing of the draw. */
    private Refusal refusalOf(List<Transfer> deal) {
        final Refusal refusal = ItemTransfers.refusalOf(with(deal, ordinaryProduct()));
        return (refusal == null) && canBeRare() ? ItemTransfers.refusalOf(with(deal, rareProduct())) : refusal;
    }

    private void tell(Refusal refusal) {
        if (refusal == Refusal.ADENA_LIMIT) {
            master.tell(refusal.message());
            customer.tell(ServerTextShown.builder(ServerText.ADENA_LIMIT_OF_OTHER)
                    .text(master.getName())
                    .build());
        } else {
            customer.tell(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
        }
    }

    private ItemHolder ordinaryProduct() {
        return new ItemHolder(recipe.getItemId(), recipe.getCount());
    }

    private ItemHolder rareProduct() {
        return new ItemHolder(recipe.getRareItemId(), recipe.getRareCount());
    }

    private boolean canBeRare() {
        return recipe.hasRareProduct()
                && ((recipe.getRareItemId() == recipe.getItemId())
                        || GameSettings.CRAFTING.get().masterwork());
    }

    private boolean isRareDrawn() {
        return canBeRare()
                && (ClockBridge.random().nextInt(100)
                        < (recipe.getRarity() * GameSettings.CRAFTING.get().masterworkChance()));
    }

    private void tellCreated(ItemHolder product) {
        final int item = product.getId();
        final int count = (int) product.getCount();
        if ((offer != null) && (count == 1)) {
            master.tell(MessageShown.builder(
                            MessageKey.S2_HAS_BEEN_CREATED_FOR_C1_AFTER_THE_PAYMENT_OF_S3_ADENA_WAS_RECEIVED)
                    .text(customer.getName())
                    .item(item)
                    .number(offer.price())
                    .build());
            customer.tell(MessageShown.builder(MessageKey.C1_CREATED_S2_AFTER_RECEIVING_S3_ADENA)
                    .text(master.getName())
                    .item(item)
                    .number(offer.price())
                    .build());
        } else if (offer != null) {
            master.tell(MessageShown.builder(MessageKey.S2_S3_HAVE_BEEN_CREATED_FOR_C1_AT_THE_PRICE_OF_S4_ADENA)
                    .text(customer.getName())
                    .number(count)
                    .item(item)
                    .number(offer.price())
                    .build());
            customer.tell(MessageShown.builder(MessageKey.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA)
                    .text(master.getName())
                    .number(count)
                    .item(item)
                    .number(offer.price())
                    .build());
        }
        customer.getPort().emit(Items.earned(item, count));
    }

    private void tellFailed() {
        if (offer == null) {
            customer.tell(MessageKey.YOU_FAILED_AT_MIXING_THE_ITEM);
            return;
        }
        master.tell(
                MessageShown.builder(MessageKey.YOUR_ATTEMPT_TO_CREATE_S2_FOR_C1_AT_THE_PRICE_OF_S3_ADENA_HAS_FAILED)
                        .text(customer.getName())
                        .item(recipe.getItemId())
                        .number(offer.price())
                        .build());
        customer.tell(MessageShown.builder(MessageKey.C1_HAS_FAILED_TO_CREATE_S2_AT_THE_PRICE_OF_S3_ADENA)
                .text(master.getName())
                .item(recipe.getItemId())
                .number(offer.price())
                .build());
    }

    private void answer(boolean succeeded) {
        customer.tell(
                offer == null ? CraftShown.of(customer, recipe, succeeded) : WorkshopCraftShown.of(master, offer));
    }
}
