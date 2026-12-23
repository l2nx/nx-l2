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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.recipe.RecipeItemInfo;
import app.l2nx.highfive.entity.item.recipe.RecipeList;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeBookItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeItemMakeInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopItemInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.ArrayList;
import java.util.List;

@SingleWriter
public class RecipeManager {
    protected RecipeManager() {}

    public void requestBookOpen(Player player, boolean isDwarvenCraft) {
        WorldPartition.assertOwner();
        final RecipeBookItemList response = new RecipeBookItemList(isDwarvenCraft, player.getMaxMp());
        response.addRecipes(isDwarvenCraft ? RecipeBooks.dwarvenOf(player) : RecipeBooks.commonOf(player));
        player.sendPacket(response);
    }

    public void requestManufactureItem(Player manufacturer, int recipeListId, Player player, long shownPrice) {
        WorldPartition.assertOwner();
        final RecipeList recipeList = RecipeData.getInstance().getValidRecipeList(player, recipeListId);
        if (recipeList == null) {
            return;
        }

        // No punishment: the owner may have changed the store or destroyed the recipe since the customer opened it.
        final WorkshopOffer listed = Workshops.offerOf(manufacturer, recipeList.getId());
        if ((listed == null)
                || (listed.price() != shownPrice)
                || !RecipeBooks.holds(manufacturer, recipeList.getId())) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final RecipeItemMaker maker = new RecipeItemMaker(manufacturer, recipeList, player);
        if (maker.valid) {
            maker.run();
        }
    }

    public void requestMakeItem(Player player, int recipeListId) {
        WorldPartition.assertOwner();
        if ((player.isInCombat() && !PlayerConfig.CRAFTING_IN_COMBAT) || Duels.isInDuel(player)) {
            player.tell(
                    MessageKey.WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            return;
        }

        final RecipeList recipeList = RecipeData.getInstance().getValidRecipeList(player, recipeListId);
        if (recipeList == null) {
            return;
        }

        if (!RecipeBooks.holds(player, recipeList.getId())) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "Warning!! Character " + player.getName() + " of account " + player.getAccountName()
                            + " sent a false recipe id.",
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        final RecipeItemMaker maker = new RecipeItemMaker(player, recipeList, player);
        if (maker.valid) {
            maker.run();
        }
    }

    private class RecipeItemMaker implements Runnable {
        protected boolean valid;
        protected final RecipeList recipeList;
        protected final Player player; // "crafter"
        protected final Player target; // "customer"
        protected final Skill skill;
        protected final int skillId;
        protected final int skillLevel;
        protected long price;

        public RecipeItemMaker(Player pPlayer, RecipeList pRecipeList, Player pTarget) {
            player = pPlayer;
            target = pTarget;
            recipeList = pRecipeList;
            valid = false;
            skillId = recipeList.isDwarvenRecipe()
                    ? CommonSkill.CREATE_DWARVEN.getId()
                    : CommonSkill.CREATE_COMMON.getId();
            skillLevel = player.getSkillLevel(skillId);
            skill = player.getKnownSkill(skillId);
            if (player.isAlikeDead()) {
                player.tell(ActionCancelled.INSTANCE);
                abort();
                return;
            }

            if (target.isAlikeDead()) {
                target.tell(ActionCancelled.INSTANCE);
                abort();
                return;
            }

            if (Exchanges.isOpen(target)) {
                target.tell(ActionCancelled.INSTANCE);
                abort();
                return;
            }

            if (Exchanges.isOpen(player)) {
                player.tell(ActionCancelled.INSTANCE);
                abort();
                return;
            }

            if (recipeList.getRecipes().length == 0) {
                player.tell(ActionCancelled.INSTANCE);
                abort();
                return;
            }

            if (recipeList.getLevel() > skillLevel) {
                player.tell(ActionCancelled.INSTANCE);
                abort();
                return;
            }

            if (player != target) {
                price = Workshops.offerOf(player, recipeList.getId()).price();
                if (target.getAdena() < price) {
                    target.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
                    abort();
                    return;
                }
            }

            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            if (listItems(plan) == null) {
                return;
            }

            final Refusal refusal = refusalOf(dealOf(plan));
            if (refusal != null) {
                refuse(refusal);
                return;
            }

            if (player.getCurrentMp() < recipeList.getMpCost()) {
                target.tell(MessageKey.NOT_ENOUGH_MP);
                abort();
                return;
            }

            updateMakeInfo(true);
            updateCurMp();

            valid = true;
        }

        @Override
        public void run() {
            if (!PlayerConfig.IS_CRAFTING_ENABLED) {
                target.tell(ServerText.CRAFT_DISABLED);
                abort();
                return;
            }

            finishCrafting();
        }

        private void finishCrafting() {
            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            final List<RecipeItemInfo> materials = listItems(plan);
            if (materials == null) {
                return;
            }

            final List<Transfer> deal = dealOf(plan);
            final Refusal refusal = refusalOf(deal);
            if (refusal != null) {
                refuse(refusal);
                return;
            }

            player.reduceCurrentMp(recipeList.getMpCost());

            final boolean success = ClockBridge.random().nextInt(100) < recipeList.getSuccessRate();
            final ItemHolder product = isRareDrawn() ? rareProduct() : ordinaryProduct();
            if (ItemTransfers.transfer(ItemProcessType.CRAFT, success ? with(deal, product) : deal, target, player)
                    != null) {
                abort();
                throw new IllegalStateException("The craft of " + recipeList.getId() + " was refused after the draw");
            }

            for (RecipeItemInfo material : materials) {
                target.getPort().emit(Items.lost(material.getItemId(), material.getQuantity()));
            }
            if (success) {
                tellCreated(product);
            } else {
                if (target != player) {
                    MessageShownBuilder msg = MessageShown.builder(
                            MessageKey.YOUR_ATTEMPT_TO_CREATE_S2_FOR_C1_AT_THE_PRICE_OF_S3_ADENA_HAS_FAILED);
                    msg.text(target.getName());
                    msg.item(recipeList.getItemId());
                    msg.number(price);
                    player.tell(msg.build());
                    msg = MessageShown.builder(MessageKey.C1_HAS_FAILED_TO_CREATE_S2_AT_THE_PRICE_OF_S3_ADENA);
                    msg.text(player.getName());
                    msg.item(recipeList.getItemId());
                    msg.number(price);
                    target.tell(msg.build());
                } else {
                    target.tell(MessageKey.YOU_FAILED_AT_MIXING_THE_ITEM);
                }
            }

            // The craft window counts what the client shows in the inventory.
            target.getInventory().show(false);
            target.getInventory().tellNow();
            updateMakeInfo(success);

            updateCurMp();
        }

        private void updateMakeInfo(boolean success) {
            if (target == player) {
                target.sendPacket(new RecipeItemMakeInfo(recipeList.getId(), target, success));
            } else {
                target.sendPacket(new RecipeShopItemInfo(player, recipeList.getId()));
            }
        }

        private void updateCurMp() {
            final StatusUpdate su = new StatusUpdate(target);
            su.addAttribute(StatusUpdate.CUR_MP, (int) target.getCurrentMp());
            target.sendPacket(su);
        }

        /**
         * Plans only unequipped free items, the ones the craft consumes; {@code null} once the customer is told what is
         * missing.
         */
        private List<RecipeItemInfo> listItems(Reference2LongMap<Item> plan) {
            final PlayerInventory inv = target.getInventory();
            final List<RecipeItemInfo> materials = new ArrayList<>();
            for (RecipeHolder recipe : recipeList.getRecipes()) {
                if (recipe.quantity() > 0) {
                    final long missing = inv.planTake(recipe.itemId(), recipe.quantity(), false, plan);
                    if (missing > 0) {
                        final MessageShownBuilder sm =
                                MessageShown.builder(MessageKey.YOU_ARE_MISSING_S2_S1_REQUIRED_TO_CREATE_THAT);
                        sm.item(recipe.itemId());
                        sm.number(missing);
                        target.tell(sm.build());

                        abort();
                        return null;
                    }

                    materials.add(new RecipeItemInfo(inv.getItemByItemId(recipe.itemId()), recipe.quantity()));
                }
            }

            return materials;
        }

        /** The materials and the price, without a product. */
        private List<Transfer> dealOf(Reference2LongMap<Item> plan) {
            final PlayerInventory inventory = target.getInventory();
            final List<Transfer> deal = new ArrayList<>(plan.size() + 2);
            plan.reference2LongEntrySet()
                    .forEach(item -> deal.add(Transfer.of(item.getKey(), item.getLongValue(), inventory, null)));
            if ((target != player) && (price > 0)) {
                deal.add(Transfer.move(Inventory.ADENA_ID, price, inventory, player.getInventory()));
            }
            return deal;
        }

        private List<Transfer> with(List<Transfer> deal, ItemHolder product) {
            final List<Transfer> all = new ArrayList<>(deal);
            all.add(Transfer.give(product.getId(), product.getCount(), target.getInventory()));
            return all;
        }

        /** Of the craft with either product, so that a refusal tells nothing of the draw. */
        private Refusal refusalOf(List<Transfer> deal) {
            final Refusal refusal = ItemTransfers.refusalOf(with(deal, ordinaryProduct()));
            return (refusal == null) && canBeRare() ? ItemTransfers.refusalOf(with(deal, rareProduct())) : refusal;
        }

        private ItemHolder ordinaryProduct() {
            return new ItemHolder(recipeList.getItemId(), recipeList.getCount());
        }

        private ItemHolder rareProduct() {
            return new ItemHolder(recipeList.getRareItemId(), recipeList.getRareCount());
        }

        private boolean canBeRare() {
            return recipeList.hasRareProduct()
                    && ((recipeList.getRareItemId() == recipeList.getItemId()) || PlayerConfig.CRAFT_MASTERWORK);
        }

        private boolean isRareDrawn() {
            return canBeRare()
                    && (ClockBridge.random().nextInt(100)
                            < (recipeList.getRarity() * PlayerConfig.CRAFT_MASTERWORK_CHANCE_RATE));
        }

        private void refuse(Refusal refusal) {
            if (refusal == Refusal.ADENA_LIMIT) {
                player.getPort().emit(MessageShown.of(refusal.message()));
                target.tell(ServerTextShown.builder(ServerText.ADENA_LIMIT_OF_OTHER)
                        .text(player.getName())
                        .build());
            } else {
                target.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
            }
            abort();
        }

        private void abort() {
            updateMakeInfo(false);
        }

        private void tellCreated(ItemHolder product) {
            final int itemId = product.getId();
            final int itemCount = (int) product.getCount();
            MessageShownBuilder sm = null;
            if (target != player) {
                if (itemCount == 1) {
                    sm = MessageShown.builder(
                            MessageKey.S2_HAS_BEEN_CREATED_FOR_C1_AFTER_THE_PAYMENT_OF_S3_ADENA_WAS_RECEIVED);
                    sm.text(target.getName());
                    sm.item(itemId);
                    sm.number(price);
                    player.tell(sm.build());

                    sm = MessageShown.builder(MessageKey.C1_CREATED_S2_AFTER_RECEIVING_S3_ADENA);
                    sm.text(player.getName());
                    sm.item(itemId);
                    sm.number(price);
                    target.tell(sm.build());
                } else {
                    sm = MessageShown.builder(MessageKey.S2_S3_HAVE_BEEN_CREATED_FOR_C1_AT_THE_PRICE_OF_S4_ADENA);
                    sm.text(target.getName());
                    sm.number(itemCount);
                    sm.item(itemId);
                    sm.number(price);
                    player.tell(sm.build());

                    sm = MessageShown.builder(MessageKey.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA);
                    sm.text(player.getName());
                    sm.number(itemCount);
                    sm.item(itemId);
                    sm.number(price);
                    target.tell(sm.build());
                }
            }

            target.getPort().emit(Items.earned(itemId, itemCount));

            updateMakeInfo(true);
        }
    }

    public static RecipeManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final RecipeManager INSTANCE = new RecipeManager();
    }
}
