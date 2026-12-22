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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.enums.StatType;
import app.l2nx.highfive.data.holders.RecipeHolder;
import app.l2nx.highfive.data.holders.RecipeStatHolder;
import app.l2nx.highfive.data.xml.ItemData;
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
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MagicSkillUse;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeBookItemList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeItemMakeInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RecipeShopItemInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SetupGauge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.recipe.WorkshopOffer;
import app.l2nx.highfive.recipe.Workshops;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2LongMap;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@SingleWriter
public class RecipeManager {
    private final Int2ObjectMap<RecipeItemMaker> activeMakers = new Int2ObjectLinkedOpenHashMap<>();

    protected RecipeManager() {}

    public void requestBookOpen(Player player, boolean isDwarvenCraft) {
        WorldPartition.assertOwner();
        if (!activeMakers.containsKey(player.getObjectId())) {
            final RecipeBookItemList response = new RecipeBookItemList(isDwarvenCraft, player.getMaxMp());
            response.addRecipes(isDwarvenCraft ? RecipeBooks.dwarvenOf(player) : RecipeBooks.commonOf(player));
            player.sendPacket(response);
            return;
        }

        player.sendPacket(SystemMessageId.YOU_MAY_NOT_ALTER_YOUR_RECIPE_BOOK_WHILE_ENGAGED_IN_MANUFACTURING);
    }

    public void requestMakeItemAbort(Player player) {
        WorldPartition.assertOwner();
        activeMakers.remove(player.getObjectId());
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
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (PlayerConfig.ALT_GAME_CREATION && activeMakers.containsKey(manufacturer.getObjectId())) {
            player.sendPacket(
                    SystemMessageId
                            .PLEASE_CLOSE_THE_SETUP_WINDOW_FOR_YOUR_PRIVATE_MANUFACTURING_STORE_OR_PRIVATE_STORE_AND_TRY_AGAIN);
            return;
        }

        final RecipeItemMaker maker = new RecipeItemMaker(manufacturer, recipeList, player);
        if (maker.valid) {
            if (PlayerConfig.ALT_GAME_CREATION) {
                activeMakers.put(manufacturer.getObjectId(), maker);
                WorldPartition.loop().schedule(maker, 100, TimeUnit.MILLISECONDS);
            } else {
                maker.run();
            }
        }
    }

    public void requestMakeItem(Player player, int recipeListId) {
        WorldPartition.assertOwner();
        if ((player.isInCombat() && !PlayerConfig.CRAFTING_IN_COMBAT) || Duels.isInDuel(player)) {
            player.sendPacket(
                    SystemMessageId
                            .WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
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

        if (PlayerConfig.ALT_GAME_CREATION && activeMakers.containsKey(player.getObjectId())) {
            final SystemMessage sm = new SystemMessage(SystemMessageId.S2_S1);
            sm.addItemName(recipeList.getItemId());
            sm.addString("You are busy creating.");
            player.sendPacket(sm);
            return;
        }

        final RecipeItemMaker maker = new RecipeItemMaker(player, recipeList, player);
        if (maker.valid) {
            if (PlayerConfig.ALT_GAME_CREATION) {
                activeMakers.put(player.getObjectId(), maker);
                WorldPartition.loop().schedule(maker, 100, TimeUnit.MILLISECONDS);
            } else {
                maker.run();
            }
        }
    }

    private class RecipeItemMaker implements Runnable {
        protected boolean valid;
        protected List<RecipeItemInfo> items = null;
        protected final RecipeList recipeList;
        protected final Player player; // "crafter"
        protected final Player target; // "customer"
        protected final Skill skill;
        protected final int skillId;
        protected final int skillLevel;
        protected int creationPasses = 1;
        protected int itemGrab;
        protected int exp = -1;
        protected int sp = -1;
        protected long price;
        protected int totalItems;
        protected int delay;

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
            player.setCrafting(true);

            if (player.isAlikeDead()) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                abort();
                return;
            }

            if (target.isAlikeDead()) {
                target.sendPacket(ActionFailed.STATIC_PACKET);
                abort();
                return;
            }

            if (Exchanges.isBusy(target)) {
                target.sendPacket(ActionFailed.STATIC_PACKET);
                abort();
                return;
            }

            if (Exchanges.isBusy(player)) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                abort();
                return;
            }

            if (recipeList.getRecipes().length == 0) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                abort();
                return;
            }

            if (recipeList.getLevel() > skillLevel) {
                player.sendPacket(ActionFailed.STATIC_PACKET);
                abort();
                return;
            }

            if (player != target) {
                price = Workshops.offerOf(player, recipeList.getId()).price();
                if (target.getAdena() < price) {
                    target.sendPacket(SystemMessageId.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
                    abort();
                    return;
                }
            }

            final Reference2LongMap<Item> plan = new Reference2LongLinkedOpenHashMap<>();
            items = listItems(plan);
            if (items == null) {
                abort();
                return;
            }

            for (RecipeItemInfo i : items) {
                totalItems += i.getQuantity();
            }

            final Refusal refusal = refusalOf(dealOf(plan));
            if (refusal != null) {
                refuse(refusal);
                return;
            }

            if (!calculateStatUse(false, false)) {
                abort();
                return;
            }

            if (PlayerConfig.ALT_GAME_CREATION) {
                calculateAltStatChange();
            }

            updateMakeInfo(true);
            updateCurMp();

            player.setCrafting(false);
            valid = true;
        }

        @Override
        public void run() {
            if (!PlayerConfig.IS_CRAFTING_ENABLED) {
                target.sendMessage("Item creation is currently disabled.");
                abort();
                return;
            }

            if ((player == null) || (target == null)) {
                log.warn("player or target == null (disconnected?), aborting{}{}", target, player);
                abort();
                return;
            }

            if (PlayerConfig.ALT_GAME_CREATION && !activeMakers.containsKey(player.getObjectId())) {
                if (target != player) {
                    target.sendMessage("Manufacture aborted");
                    player.sendMessage("Manufacture aborted");
                } else {
                    player.sendMessage("Item creation aborted");
                }

                abort();
                return;
            }

            if (PlayerConfig.ALT_GAME_CREATION && !items.isEmpty()) {
                if (!calculateStatUse(true, true)) {
                    return;
                }

                updateCurMp();
                grabSomeItems();

                if (!items.isEmpty()) {
                    delay = (int) (PlayerConfig.ALT_GAME_CREATION_SPEED
                            * player.getMReuseRate(skill)
                            * GameTime.TICKS_PER_SECOND
                            * GameTime.MILLIS_IN_TICK);

                    player.broadcastSkillPacket(new MagicSkillUse(player, skillId, skillLevel, delay, 0), player);
                    player.sendPacket(new SetupGauge(player.getObjectId(), 0, delay));
                    WorldPartition.loop().schedule(this, 100 + delay, TimeUnit.MILLISECONDS);
                } else {
                    player.sendPacket(new SetupGauge(player.getObjectId(), 0, delay));
                    // TODO: cancel the craft when an abort arrives during this delay (#82).
                    WorldPartition.loop().schedule(this::finishCrafting, delay, TimeUnit.MILLISECONDS);
                }
            } else {
                finishCrafting();
            }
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

            if (!PlayerConfig.ALT_GAME_CREATION) {
                calculateStatUse(false, true);
            }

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
                    SystemMessage msg = new SystemMessage(
                            SystemMessageId.YOUR_ATTEMPT_TO_CREATE_S2_FOR_C1_AT_THE_PRICE_OF_S3_ADENA_HAS_FAILED);
                    msg.addString(target.getName());
                    msg.addItemName(recipeList.getItemId());
                    msg.addLong(price);
                    player.sendPacket(msg);
                    msg = new SystemMessage(SystemMessageId.C1_HAS_FAILED_TO_CREATE_S2_AT_THE_PRICE_OF_S3_ADENA);
                    msg.addString(player.getName());
                    msg.addItemName(recipeList.getItemId());
                    msg.addLong(price);
                    target.sendPacket(msg);
                } else {
                    target.sendPacket(SystemMessageId.YOU_FAILED_AT_MIXING_THE_ITEM);
                }
            }

            // The craft window counts what the client shows in the inventory.
            target.getInventory().show(false);
            target.getInventory().tellNow();
            updateMakeInfo(success);

            updateCurMp();
            activeMakers.remove(player.getObjectId());
            player.setCrafting(false);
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

        private void grabSomeItems() {
            int grabItems = itemGrab;
            while ((grabItems > 0) && !items.isEmpty()) {
                final RecipeItemInfo item = items.get(0);
                final int count = item.getQuantity() >= grabItems ? grabItems : item.getQuantity();
                item.setQuantity(item.getQuantity() - count);
                if (item.getQuantity() <= 0) {
                    items.remove(0);
                } else {
                    items.set(0, item);
                }

                grabItems -= count;
                if (target == player) {
                    final SystemMessage sm = new SystemMessage(SystemMessageId.EQUIPPED_S1_S2);
                    sm.addLong(count);
                    sm.addItemName(item.getItemId());
                    player.sendPacket(sm);
                } else {
                    target.sendMessage(
                            "Manufacturer " + player.getName() + " used " + count + " " + item.getItemName());
                }
            }
        }

        private void calculateAltStatChange() {
            itemGrab = skillLevel;
            for (RecipeStatHolder altStatChange : recipeList.getAltStatChange()) {
                if (altStatChange.getType() == StatType.XP) {
                    exp = altStatChange.getValue();
                } else if (altStatChange.getType() == StatType.SP) {
                    sp = altStatChange.getValue();
                } else if (altStatChange.getType() == StatType.GIM) {
                    itemGrab *= altStatChange.getValue();
                }
            }

            creationPasses = (totalItems / itemGrab) + ((totalItems % itemGrab) != 0 ? 1 : 0);
            if (creationPasses < 1) {
                creationPasses = 1;
            }
        }

        private boolean calculateStatUse(boolean isWait, boolean isReduce) {
            boolean ret = true;
            for (RecipeStatHolder statUse : recipeList.getStatUse()) {
                final double modifiedValue = statUse.getValue() / creationPasses;
                if (statUse.getType() == StatType.HP) {
                    // Crafting must not kill the crafter, hence the strict comparison.
                    if (player.getCurrentHp() <= modifiedValue) {
                        if (PlayerConfig.ALT_GAME_CREATION && isWait) {
                            player.sendPacket(new SetupGauge(player.getObjectId(), 0, delay));
                            WorldPartition.loop().schedule(this, 100 + delay, TimeUnit.MILLISECONDS);
                        } else {
                            target.sendPacket(SystemMessageId.NOT_ENOUGH_HP);
                            abort();
                        }

                        ret = false;
                    } else if (isReduce) {
                        player.reduceCurrentHp(modifiedValue, player, skill);
                    }
                } else if (statUse.getType() == StatType.MP) {
                    if (player.getCurrentMp() < modifiedValue) {
                        if (PlayerConfig.ALT_GAME_CREATION && isWait) {
                            player.sendPacket(new SetupGauge(player.getObjectId(), 0, delay));
                            WorldPartition.loop().schedule(this, 100 + delay, TimeUnit.MILLISECONDS);
                        } else {
                            target.sendPacket(SystemMessageId.NOT_ENOUGH_MP);
                            abort();
                        }

                        ret = false;
                    } else if (isReduce) {
                        player.reduceCurrentMp(modifiedValue);
                    }
                } else {
                    target.sendMessage("Recipe error!!!, please tell this to your GM.");
                    ret = false;
                    abort();
                }
            }

            return ret;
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
                        final SystemMessage sm =
                                new SystemMessage(SystemMessageId.YOU_ARE_MISSING_S2_S1_REQUIRED_TO_CREATE_THAT);
                        sm.addItemName(recipe.itemId());
                        sm.addLong(missing);
                        target.sendPacket(sm);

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
            final int rareItemId = recipeList.getRareItemId();
            return (rareItemId != -1) && ((rareItemId == recipeList.getItemId()) || PlayerConfig.CRAFT_MASTERWORK);
        }

        private boolean isRareDrawn() {
            return canBeRare()
                    && (ClockBridge.random().nextInt(100)
                            < (recipeList.getRarity() * PlayerConfig.CRAFT_MASTERWORK_CHANCE_RATE));
        }

        private void refuse(Refusal refusal) {
            if (refusal == Refusal.ADENA_LIMIT) {
                player.getPort().emit(MessageShown.of(refusal.message()));
                target.sendMessage(player.getName() + " cannot hold that much adena.");
            } else {
                target.getPort().emit(MessageShown.of(refusal.message(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA)));
            }
            abort();
        }

        private void abort() {
            updateMakeInfo(false);
            player.setCrafting(false);
            activeMakers.remove(player.getObjectId());
        }

        private void tellCreated(ItemHolder product) {
            final int itemId = product.getId();
            final int itemCount = (int) product.getCount();
            SystemMessage sm = null;
            if (target != player) {
                if (itemCount == 1) {
                    sm = new SystemMessage(
                            SystemMessageId.S2_HAS_BEEN_CREATED_FOR_C1_AFTER_THE_PAYMENT_OF_S3_ADENA_WAS_RECEIVED);
                    sm.addString(target.getName());
                    sm.addItemName(itemId);
                    sm.addLong(price);
                    player.sendPacket(sm);

                    sm = new SystemMessage(SystemMessageId.C1_CREATED_S2_AFTER_RECEIVING_S3_ADENA);
                    sm.addString(player.getName());
                    sm.addItemName(itemId);
                    sm.addLong(price);
                    target.sendPacket(sm);
                } else {
                    sm = new SystemMessage(SystemMessageId.S2_S3_HAVE_BEEN_CREATED_FOR_C1_AT_THE_PRICE_OF_S4_ADENA);
                    sm.addString(target.getName());
                    sm.addInt(itemCount);
                    sm.addItemName(itemId);
                    sm.addLong(price);
                    player.sendPacket(sm);

                    sm = new SystemMessage(SystemMessageId.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA);
                    sm.addString(player.getName());
                    sm.addInt(itemCount);
                    sm.addItemName(itemId);
                    sm.addLong(price);
                    target.sendPacket(sm);
                }
            }

            target.getPort().emit(Items.earned(itemId, itemCount));

            if (PlayerConfig.ALT_GAME_CREATION) {
                final int recipeLevel = recipeList.getLevel();
                if (exp < 0) {
                    exp = ItemData.getInstance()
                                    .getTemplate(recipeList.getItemId())
                                    .getReferencePrice()
                            * itemCount;
                    exp /= recipeLevel;
                }

                if (sp < 0) {
                    sp = exp / 10;
                }

                if (itemId == recipeList.getRareItemId()) {
                    exp *= PlayerConfig.ALT_GAME_CREATION_RARE_XPSP_RATE;
                    sp *= PlayerConfig.ALT_GAME_CREATION_RARE_XPSP_RATE;
                }

                if (exp < 0) {
                    exp = 0;
                }

                if (sp < 0) {
                    sp = 0;
                }

                for (int i = skillLevel; i > recipeLevel; i--) {
                    exp /= 4;
                    sp /= 4;
                }

                // Slower crafting (higher ALT_GAME_CREATION_SPEED) yields more XP/SP.
                player.addExpAndSp(
                        (int) player.calcStat(
                                Stat.EXPSP_RATE,
                                exp * PlayerConfig.ALT_GAME_CREATION_XP_RATE * PlayerConfig.ALT_GAME_CREATION_SPEED,
                                null,
                                null),
                        (int) player.calcStat(
                                Stat.EXPSP_RATE,
                                sp * PlayerConfig.ALT_GAME_CREATION_SP_RATE * PlayerConfig.ALT_GAME_CREATION_SPEED,
                                null,
                                null));
            }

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
