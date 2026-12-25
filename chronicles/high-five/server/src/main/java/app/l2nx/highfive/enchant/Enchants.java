/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.enchant;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.EnchantItemData;
import app.l2nx.highfive.enchant.view.EnchantEnded;
import app.l2nx.highfive.enchant.view.EnchantEnded.End;
import app.l2nx.highfive.enchant.view.EnchantItemPlaced;
import app.l2nx.highfive.enchant.view.EnchantScrollPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportPlaced;
import app.l2nx.highfive.enchant.view.EnchantSupportTakenOut;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.enchant.view.ScrollWindowShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enchant.EnchantResultType;
import app.l2nx.highfive.entity.item.enchant.EnchantScroll;
import app.l2nx.highfive.entity.item.enchant.EnchantSupportItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.WornItems;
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

    /** Without a use of the scroll: the window has stayed open after an enchant. */
    public static void putScroll(Player player, int scrollHandle) {
        final Item scroll = player.getInventory().getItemByObjectId(scrollHandle);
        if ((scroll == null)
                || (EnchantItemData.getInstance().getEnchantScroll(scroll) == null)
                || !mayUse(player, scroll)
                || Exchanges.isOpen(player)
                || PrivateStores.isOpen(player)) {
            player.tell(MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            EnchantWindows.closeScroll(player);
            player.tell(new EnchantScrollPlaced(0));
            return;
        }
        EnchantWindows.openWithoutUse(player, scroll, ClockBridge.gameMillis());
        player.tell(new EnchantScrollPlaced(scrollHandle));
    }

    public static void takeSupportOut(Player player) {
        if (EnchantWindows.isScrollOpen(player)) {
            EnchantWindows.removeSupport(player);
        }
        player.tell(new EnchantSupportTakenOut());
    }

    public static void cancel(Player player) {
        player.tell(new ScrollEnchantCancelled());
        EnchantWindows.closeScroll(player);
    }

    public static void putItem(Player player, int itemHandle) {
        if ((itemHandle == 0) || EnchantWindows.isEnchanting(player)) {
            return;
        }
        final Item scroll = EnchantWindows.scrollOf(player);
        if (scroll == null) {
            player.tell(new EnchantItemPlaced(0));
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(itemHandle);
        if (item == null) {
            // It may have left the inventory before the client knew.
            player.tell(MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            player.tell(new EnchantItemPlaced(0));
            return;
        }
        final EnchantScroll data = EnchantItemData.getInstance().getEnchantScroll(scroll);
        if (data == null) {
            log.warn("{} used the scroll {} without enchant data", player, scroll.getId());
        }
        if ((data == null) || !data.isValid(item, null)) {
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

    /**
     * Decides how it ends before it takes the scroll, so a refusal costs nothing.
     *
     * @param afterABar the client shows a bar that has to fill first
     * @param windowStays the client keeps its window open for the next item
     */
    public static void enchant(Player player, int itemHandle, boolean afterABar, boolean windowStays) {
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
        final EnchantSupportItem supportData = EnchantItemData.getInstance().getSupportItem(support);
        if (!data.isValid(item, supportData)) {
            refuse(player, MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            return;
        }
        if (!EnchantWindows.isScrollUsed(player)
                && (!EnchantWindows.isRested(player, ClockBridge.gameMillis()) || !mayUse(player, scroll))) {
            refuse(player, MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            return;
        }
        if (afterABar && !EnchantWindows.isBarFull(player)) {
            cancel(player);
            return;
        }
        final EnchantResultType result = data.calculateSuccess(player, item, supportData);
        if (result == EnchantResultType.ERROR) {
            refuse(player, MessageKey.INAPPROPRIATE_ENCHANT_CONDITIONS);
            return;
        }
        final List<Transfer> price = new ArrayList<>(2);
        price.add(Transfer.of(scroll, 1, player.getInventory(), null));
        if (support != null) {
            price.add(Transfer.of(support, 1, player.getInventory(), null));
        }
        if (ItemTransfers.transfer(ItemProcessType.FEE, price, player, item) != null) {
            refuse(player, MessageKey.INCORRECT_ITEM_COUNT);
            return;
        }
        final int level = item.getEnchantLevel();
        if (result == EnchantResultType.SUCCESS) {
            succeed(player, item, data);
        } else {
            fail(player, item, data);
        }
        write(result, player, item, level, scroll, support);
        player.getInventory().tellNow();
        player.broadcastUserInfo();
        if (windowStays && (player.getInventory().getItemByObjectId(item.getObjectId()) != null)) {
            EnchantWindows.useAgain(player, ClockBridge.gameMillis());
        } else {
            EnchantWindows.closeScroll(player);
        }
    }

    /** What the use of a scroll asks of a player: an enchant without one asks for it here. */
    private static boolean mayUse(Player player, Item scroll) {
        return !player.isAlikeDead()
                && !player.isStunned()
                && !player.isParalyzed()
                && !player.isSleeping()
                && !player.isControlBlocked()
                && !player.isMounted()
                && !player.isCastingNow()
                && !player.isInsideZone(ZoneId.JAIL)
                && !Angling.isFishing(player)
                && player.getInventory().canManipulateWithItemId(scroll.getId())
                && scroll.getTemplate().checkCondition(player, player, true);
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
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
            WornItems.takeOff(player, item);
        }
        if (scroll.isBlessed()) {
            player.tell(MessageKey.THE_BLESSED_ENCHANT_FAILED_THE_ENCHANT_VALUE_OF_THE_ITEM_BECAME_0);
            item.setEnchantLevel(0);
            end(player, End.RESET, 0);
            return;
        }
        destroy(player, item);
    }

    private static void destroy(Player player, Item item) {
        // Asked before the item is gone.
        final int crystals = item.getCrystalCount() - ((item.getTemplate().getCrystalCount() + 1) / 2);
        if (!ItemTransfers.take(ItemProcessType.DESTROY, player, item, item.getCount(), null)) {
            cancel(player);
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
        if (GameSettings.AUDIT.get().itemEnchants()) {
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
