/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantEnded.End;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportPlaced;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.enchant.view.ScrollWindowShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enchant.EnchantResultType;
import app.l2nx.highfive.entity.item.enchant.EnchantScroll;
import app.l2nx.highfive.entity.item.enchant.EnchantSupportItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Raises the level of weapons, armour and jewels with a scroll: what goes into the window, and how it ends. */
@Slf4j
public final class Enchants {
    private static final Logger ENCHANT_ITEMS_LOG = LoggerFactory.getLogger("enchant.items");

    private Enchants() {}

    /** The player uses the scroll. */
    public static void open(Player player, Item scroll) {
        EnchantWindows.openWithScroll(player, scroll);
        player.tell(new ScrollWindowShown(scroll.getId()));
        player.tell(MessageKey.SELECT_ITEM_TO_ENCHANT);
    }

    public static void cancel(Player player) {
        player.tell(new ScrollEnchantCancelled());
        EnchantWindows.closeScroll(player);
    }

    public static void putItem(Player player, int itemHandle) {
        final Item scroll = EnchantWindows.scrollOf(player);
        if ((itemHandle == 0) || (scroll == null) || EnchantWindows.isEnchanting(player)) {
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        if (item == null) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    player + " put an item into the enchant window that it does not have",
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        }
        final EnchantScroll data = EnchantItemData.getInstance().getEnchantScroll(scroll);
        if (data == null) {
            log.warn("{} used the scroll {} without enchant data", player, scroll.getId());
        }
        if (!item.isEnchantable() || (data == null) || !data.isValid(item, null)) {
            player.tell(MessageKey.DOES_NOT_FIT_STRENGTHENING_CONDITIONS_OF_THE_SCROLL);
            EnchantWindows.closeScroll(player);
            player.tell(new EnchantItemPlaced(0));
            return;
        }
        EnchantWindows.placeTarget(player, ClockBridge.gameMillis());
        player.tell(new EnchantItemPlaced(itemHandle));
    }

    public static void putSupport(Player player, int supportHandle, int itemHandle) {
        if (!EnchantWindows.isEnchanting(player)) {
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Item scroll = EnchantWindows.scrollOf(player);
        final Item support = player.getInventory().getItemByObjectId(supportHandle);
        if ((item == null) || (scroll == null) || (support == null)) {
            player.tell(MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            EnchantWindows.removeSupport(player);
            return;
        }
        final EnchantScroll data = EnchantItemData.getInstance().getEnchantScroll(scroll);
        final EnchantSupportItem supportData = EnchantItemData.getInstance().getSupportItem(support);
        if ((data == null) || (supportData == null) || !data.isValid(item, supportData)) {
            player.tell(MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            EnchantWindows.removeSupport(player);
            player.tell(new EnchantSupportPlaced(0));
            return;
        }
        EnchantWindows.placeSupport(player, support);
        player.tell(new EnchantSupportPlaced(supportHandle));
    }

    /** @param afterABar the client shows a bar that has to fill first */
    public static void enchant(Player player, int itemHandle, boolean afterABar) {
        if (itemHandle == 0) {
            return;
        }
        if (Exchanges.isOpen(player) || PrivateStores.isOpen(player)) {
            player.tell(MessageKey.YOU_CANNOT_ENCHANT_WHILE_OPERATING_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            EnchantWindows.closeScroll(player);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        final Item scroll = EnchantWindows.scrollOf(player);
        if ((item == null) || (scroll == null)) {
            refuse(player, MessageKey.YOU_HAVE_CANCELLED_THE_ENCHANTING_PROCESS);
            return;
        }
        final EnchantScroll data = EnchantItemData.getInstance().getEnchantScroll(scroll);
        if (data == null) {
            return;
        }
        final Item support = EnchantWindows.supportOf(player);
        final EnchantSupportItem supportData =
                support == null ? null : EnchantItemData.getInstance().getSupportItem(support);
        if ((support != null) && (supportData == null)) {
            EnchantWindows.closeScroll(player);
            return;
        }
        if (!data.isValid(item, supportData)
                || (PlayerConfig.DISABLE_OVER_ENCHANTING && (item.getEnchantLevel() == data.getMaxEnchantLevel()))) {
            refuse(player, MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            return;
        }
        if (afterABar && !EnchantWindows.isBarFull(player)) {
            punish(player, "enchants with a program");
            return;
        }
        final List<Transfer> price = new ArrayList<>(2);
        price.add(Transfer.of(scroll, 1, player.getInventory(), null));
        if (support != null) {
            price.add(Transfer.of(support, 1, player.getInventory(), null));
        }
        if (ItemTransfers.transfer(ItemProcessType.FEE, price, player, item) != null) {
            player.tell(MessageKey.INCORRECT_ITEM_COUNT);
            punish(player, "tried to enchant with a scroll or a support item it does not have");
            return;
        }
        if ((item.getOwnerId() != player.getObjectId()) || !item.isEnchantable()) {
            refuse(player, MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            return;
        }
        final EnchantResultType result = data.calculateSuccess(player, item, supportData);
        final int level = item.getEnchantLevel();
        switch (result) {
            case ERROR -> refuse(player, MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            case SUCCESS -> succeed(player, item, data);
            case FAILURE -> fail(player, item, data);
        }
        write(result, player, item, level, scroll, support);
        player.getInventory().tellNow();
        player.broadcastUserInfo();
        EnchantWindows.closeScroll(player);
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        cancel(player);
    }

    private static void punish(Player player, String why) {
        PunishmentManager.handleIllegalPlayerAction(player, player + " " + why, GeneralConfig.DEFAULT_PUNISH);
        cancel(player);
    }

    private static void succeed(Player player, Item item, EnchantScroll scroll) {
        if (scroll.getChance(player, item) > 0) {
            item.setEnchantLevel(item.getEnchantLevel() + 1);
            if (item.isEquipped()) {
                player.getInventory().showLater();
            }
        }
        end(player, End.SUCCEEDED, item.getEnchantLevel());
        final int level = item.getEnchantLevel();
        if (level == (item.isArmor() ? 6 : 7) || (!item.isArmor() && (level == 15))) {
            celebrate(player, item);
        }
        if (item.isArmor() && (level == 4) && item.isEquipped()) {
            final Skill skill = item.getTemplate().getEnchant4Skill();
            if (skill != null) {
                player.addSkill(skill, false);
                player.sendSkillList();
            }
        }
        player.broadcastUserInfo();
    }

    private static void celebrate(Player player, Item item) {
        Replication.emit(
                player,
                MessageShown.builder(MessageKey.C1_HAS_SUCCESSFULLY_ENCHANTED_A_S2_S3)
                        .text(player.getName())
                        .number(item.getEnchantLevel())
                        .item(item.getId())
                        .build());
        final Skill firework = CommonSkill.FIREWORK.getSkill();
        if (firework != null) {
            Replication.emit(
                    player,
                    SkillAnimationPlayed.of(player, firework.getId(), firework.getLevel(), firework.getHitTime()));
        }
    }

    private static void fail(Player player, Item item, EnchantScroll scroll) {
        if (scroll.isSafe()) {
            player.tell(
                    MessageKey.ENCHANT_FAILED_THE_ENCHANT_LEVEL_FOR_THE_CORRESPONDING_ITEM_WILL_BE_EXACTLY_RETAINED);
            end(player, End.RETAINED, item.getEnchantLevel());
            return;
        }
        if (item.isEquipped()) {
            takeOff(player, item);
        }
        if (scroll.isBlessed()) {
            player.tell(MessageKey.THE_BLESSED_ENCHANT_FAILED_THE_ENCHANT_VALUE_OF_THE_ITEM_BECAME_0);
            item.setEnchantLevel(0);
            end(player, End.RESET, 0);
            return;
        }
        destroy(player, item);
    }

    private static void takeOff(Player player, Item item) {
        player.tell(
                item.isEnchanted()
                        ? MessageShown.builder(MessageKey.THE_EQUIPMENT_S1_S2_HAS_BEEN_REMOVED)
                                .number(item.getEnchantLevel())
                                .item(item.getId())
                                .build()
                        : MessageShown.builder(MessageKey.S1_HAS_BEEN_DISARMED)
                                .item(item.getId())
                                .build());
        player.getInventory().unEquipItemInSlotAndRecord(item.getLocationSlot());
    }

    private static void destroy(Player player, Item item) {
        // Asked before the item is gone.
        final int crystals = item.getCrystalCount() - ((item.getTemplate().getCrystalCount() + 1) / 2);
        if (!ItemTransfers.take(ItemProcessType.DESTROY, player, item, item.getCount(), null)) {
            punish(player, "keeps an item that a failed enchant destroys");
            return;
        }
        final int crystalId = item.getTemplate().getCrystalItemId();
        if ((crystalId == 0) || !item.getTemplate().isCrystallizable()) {
            end(player, End.DESTROYED, 0);
            return;
        }
        final int count = Math.max(1, crystals);
        Items.grant(ItemProcessType.COMPENSATE, player, crystalId, count, item);
        player.tell(EnchantEnded.builder()
                .end(End.DESTROYED)
                .crystalTemplateId(crystalId)
                .crystals(count)
                .build());
    }

    private static void end(Player player, End end, int level) {
        player.tell(EnchantEnded.builder().end(end).level(level).build());
    }

    private static void write(
            EnchantResultType result, Player player, Item item, int levelBefore, Item scroll, Item support) {
        if (GeneralConfig.LOG_ITEM_ENCHANTS && (result != EnchantResultType.ERROR)) {
            ENCHANT_ITEMS_LOG.info(
                    "{}, character {} [{}], account {}, IP {}, {} [{}] +{} now +{}, scroll {}, support {}",
                    result,
                    player.getName(),
                    player.getObjectId(),
                    player.getAccountName(),
                    player.getIPAddress(),
                    item.getName(),
                    item.getObjectId(),
                    levelBefore,
                    item.getEnchantLevel(),
                    scroll,
                    support);
        }
    }
}
