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
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.EnchantItemGroupsData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.inventory.EquipChecks;
import app.l2nx.highfive.inventory.view.GroupReuseShown;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.AuditLog;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.PacketLimit;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class UseItemHandler implements ContextCommandHandler<Player, UseItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, UseItem command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.USE_ITEM)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (player.isInsideZone(ZoneId.JAIL)) {
            player.tell(ServerText.CANNOT_USE_ITEMS_IN_JAIL);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(command.itemHandle());
        if (item == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!isFree(player, item) || !mayUse(player, item) || !isReady(player, item)) {
            return;
        }
        player.onActionRequest();
        if (item.isEquipable()) {
            equip(player, item);
        } else if (isForTheRodInHand(player, item)) {
            putOnTheHook(player, item);
        } else {
            use(player, item, command.ctrlPressed());
        }
    }

    /** The handler of a pet collar asks for itself. */
    private static boolean isFree(Player player, Item item) {
        if (item.isEtcItem() && (item.getEtcItem().getItemType() == EtcItemType.PET_COLLAR)) {
            return true;
        }
        if (Exchanges.isOpen(player)) {
            player.tell(MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
            return false;
        }
        if (PrivateStores.isOpen(player)) {
            player.tell(MessageKey.YOU_MAY_NOT_USE_ITEMS_IN_A_PRIVATE_STORE_OR_PRIVATE_WORK_SHOP);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return true;
    }

    private static boolean mayUse(Player player, Item item) {
        final ItemTemplate template = item.getTemplate();
        if (template.getType2() == ItemTemplate.TYPE2_QUEST) {
            player.tell(MessageKey.YOU_CANNOT_USE_QUEST_ITEMS);
            return false;
        }
        if (isHelpless(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (!player.getInventory().canManipulateWithItemId(item.getId())) {
            tellUnsuitable(player, item);
            return false;
        }
        if (!item.isEquipped() && !template.checkCondition(player, player, true)) {
            // Not every condition has a message of its own.
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (Angling.isFishing(player) && (template.getDefaultAction() != ActionType.FISHINGSHOT)) {
            player.tell(MessageKey.YOU_CANNOT_DO_THAT_WHILE_FISHING_3);
            return false;
        }
        if (!GameSettings.KARMA.get().teleports() && (Karma.of(player) > 0) && isTeleporting(template)) {
            tellUnsuitable(player, item);
            return false;
        }
        return true;
    }

    private static boolean isHelpless(Player player) {
        return player.isStunned()
                || player.isParalyzed()
                || player.isSleeping()
                || player.isControlBlocked()
                || player.isAlikeDead();
    }

    private static void tellUnsuitable(Player player, Item item) {
        player.tell(MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS)
                .item(item.getId())
                .build());
    }

    private static boolean isTeleporting(ItemTemplate template) {
        final SkillHolder[] skills = template.getSkills();
        if (skills == null) {
            return false;
        }
        for (SkillHolder holder : skills) {
            final Skill skill = holder.getSkill();
            if ((skill != null) && skill.hasEffectType(EffectType.TELEPORT)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isReady(Player player, Item item) {
        if (item.getReuseDelay() <= 0) {
            return true;
        }
        long left = Cooldowns.leftMillis(player, item);
        if (left <= 0) {
            left = Cooldowns.leftMillisOfGroup(player, item.getSharedReuseGroup());
        }
        if (left <= 0) {
            return true;
        }
        tellReuse(player, item, Duration.ofMillis(left));
        showGroupReuse(player, item, left);
        return false;
    }

    private static void tellReuse(Player player, Item item, Duration left) {
        final MessageShownBuilder message;
        if (left.toHours() > 0) {
            message = MessageShown.builder(
                            MessageKey.THERE_ARE_S2_HOUR_S_S3_MINUTE_S_AND_S4_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME)
                    .item(item.getId())
                    .number((int) left.toHours())
                    .number(left.toMinutesPart());
        } else if (left.toMinutes() > 0) {
            message = MessageShown.builder(MessageKey.THERE_ARE_S2_MINUTE_S_S3_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME)
                    .item(item.getId())
                    .number(left.toMinutesPart());
        } else {
            message = MessageShown.builder(MessageKey.THERE_ARE_S2_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME)
                    .item(item.getId());
        }
        player.tell(message.number(left.toSecondsPart()).build());
    }

    private static void showGroupReuse(Player player, Item item, long leftMillis) {
        if (item.getSharedReuseGroup() > 0) {
            player.tell(GroupReuseShown.builder()
                    .itemTemplateId(item.getId())
                    .reuseGroup(item.getSharedReuseGroup())
                    .left(Duration.ofMillis(leftMillis))
                    .total(Duration.ofMillis(item.getReuseDelay()))
                    .build());
        }
    }

    private static void equip(Player player, Item item) {
        if (!EquipChecks.admits(player, item)) {
            return;
        }
        if (PlayerConfig.OVER_ENCHANT_PROTECTION
                && !player.isGM()
                && EnchantItemGroupsData.getInstance().isOverEnchanted(item)) {
            destroyOverEnchanted(player, item);
            return;
        }
        // A hit under way lands with the weapon it began with.
        final long untilTheHitLands = player.getAttackEndTime() - ClockBridge.gameMillis();
        if (untilTheHitLands > 0) {
            WorldPartition.loop()
                    .schedule(() -> equipAfterTheHit(player, item), untilTheHitLands, TimeUnit.MILLISECONDS);
        } else {
            player.useEquippableItem(item, true);
        }
    }

    // The player may have taken up a flag meanwhile, which nothing pushes out of the hand.
    private static void equipAfterTheHit(Player player, Item item) {
        if (player.getInventory().canManipulateWithItemId(item.getId()) && !EquipChecks.isBarred(player, item)) {
            player.useEquippableItem(item, false);
        }
    }

    private static void destroyOverEnchanted(Player player, Item item) {
        AuditLog.found(player, "over-enchanted, taken away: +" + item.getEnchantLevel() + " " + item);
        ItemTransfers.take(ItemProcessType.DESTROY, player, item, item.getCount(), null);
        player.tell(ServerText.OVER_ENCHANTED_ITEMS);
        player.tell(ScreenTextShown.of(ServerText.OVER_ENCHANTED_ITEMS, Duration.ofSeconds(6)));
    }

    private static boolean isForTheRodInHand(Player player, Item item) {
        final Weapon weapon = player.getActiveWeaponItem();
        return (weapon != null)
                && (weapon.getItemType() == WeaponType.FISHINGROD)
                && (item.getItemType() == EtcItemType.LURE);
    }

    private static void putOnTheHook(Player player, Item lure) {
        if (lure.isEquipped()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        player.getInventory().setPaperdollItem(Inventory.PAPERDOLL_LHAND, lure);
        player.broadcastUserInfo();
        player.getInventory().show(false);
    }

    private static void use(Player player, Item item, boolean ctrlPressed) {
        final EtcItem template = item.getEtcItem();
        final IItemHandler handler = ItemHandler.getInstance().getHandler(template);
        if (handler == null) {
            if ((template != null) && (template.getHandlerName() != null)) {
                log.warn("Unmanaged Item handler: {} for Item Id: {}!", template.getHandlerName(), item.getId());
            }
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        // Taken before: the handler may use the last one up.
        final int reuse = item.getReuseDelay();
        if (!handler.onItemUse(player, item, ctrlPressed)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        // The reuse of a skill begins with its cast.
        if (reuse > 0) {
            Cooldowns.start(player, item, reuse);
            showGroupReuse(player, item, reuse);
        }
    }
}
