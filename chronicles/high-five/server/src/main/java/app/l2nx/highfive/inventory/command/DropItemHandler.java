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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.GMAudit;
import app.l2nx.highfive.util.PacketLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class DropItemHandler implements ContextCommandHandler<Player, DropItem> {
    private static final int REACH = 150;
    private static final int REACH_UP_OR_DOWN = 50;
    private static final long ADENA_WORTH_A_REPORT = 1_000_000;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, DropItem command) {
        if (player.isDead() || !player.getClient().getFloodProtectors().admits(PacketLimit.DROP_ITEM)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(command.itemHandle());
        if (!mayDiscard(player, item, command) || !mayDrop(player) || !isLeftAloneByCasts(player, item, command)) {
            return;
        }
        if ((item.getTemplate().getType2() == ItemTemplate.TYPE2_QUEST) && !player.isGM()) {
            player.tell(MessageKey.THAT_ITEM_CANNOT_BE_DISCARDED_OR_EXCHANGED);
            return;
        }
        if (!player.isInsideRadius2D(command.x(), command.y(), 0, REACH)
                || (Math.abs((long) command.z() - player.getZ()) > REACH_UP_OR_DOWN)) {
            player.tell(MessageKey.YOU_CANNOT_DISCARD_SOMETHING_THAT_FAR_AWAY_FROM_YOU);
            return;
        }
        if (!player.getInventory().canManipulateWithItemId(item.getId())) {
            player.tell(ServerText.CANNOT_USE_ITEM);
            return;
        }
        final ServerText refusal = GroundItems.refusalOf(player, command.x(), command.y(), command.z());
        if (refusal != null) {
            RefusalLog.write(player, refusal, command);
            player.tell(refusal);
            return;
        }
        if (item.isEquipped()) {
            takeOff(player, item);
        }
        final GroundItem dropped =
                GroundItems.put(player, item, command.count(), command.x(), command.y(), command.z());
        if (dropped == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        report(player, dropped.item(), command);
    }

    private static boolean mayDiscard(Player player, Item item, DropItem command) {
        final boolean restrictionsLifted =
                player.isGM() && GameSettings.ADMIN.get().boundItems();
        if ((item == null)
                || (command.count() == 0)
                || !player.validateItemManipulation(command.itemHandle(), ItemProcessType.DROP)
                || (!GeneralConfig.ALLOW_DISCARDITEM && !player.isGM())
                || (!item.isDropable() && !restrictionsLifted)
                || ((item.getItemType() == EtcItemType.PET_COLLAR) && KeptPetItems.areControlItemsHeld(player))
                || player.isInsideZone(ZoneId.NO_ITEM_DROP)) {
            player.tell(
                    (item != null) && item.isAugmented()
                            ? MessageKey.THE_AUGMENTED_ITEM_CANNOT_BE_DISCARDED
                            : MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
            return false;
        }
        if (item.isQuestItem() && !restrictionsLifted) {
            player.tell(MessageKey.THAT_ITEM_CANNOT_BE_DISCARDED_OR_EXCHANGED);
            return false;
        }
        if ((command.count() > item.getCount())
                || (GameSettings.TELEPORT.get().protection().afterEntry().isPositive()
                        && player.isInvul()
                        && !player.isGM())) {
            player.tell(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
            return false;
        }
        if ((command.count() < 0) || (!item.isStackable() && (command.count() > 1))) {
            RefusalLog.write(player, ImpossibleRequest.DROP_COUNT, command);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return true;
    }

    private static boolean mayDrop(Player player) {
        if (GeneralConfig.JAIL_DISABLE_TRANSACTION && player.isJailed()) {
            player.tell(ServerText.CANNOT_DROP_IN_JAIL);
            return false;
        }
        if (!player.getAccessLevel().allowTransaction()) {
            player.tell(ServerText.TRANSACTIONS_DISABLED);
            player.tell(MessageKey.NOTHING_HAPPENED);
            return false;
        }
        if (Exchanges.isOpen(player) || PrivateStores.isOpen(player)) {
            player.tell(
                    MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
            return false;
        }
        if (Angling.isFishing(player)) {
            player.tell(MessageKey.YOU_CANNOT_DO_THAT_WHILE_FISHING_2);
            return false;
        }
        if (player.isFlying()) {
            player.tell(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
            return false;
        }
        return true;
    }

    private static boolean isLeftAloneByCasts(Player player, Item item, DropItem command) {
        for (Skill skill : Casts.skillsOf(player)) {
            final long left =
                    player.getInventory().getInventoryItemCount(item.getId(), -1) - skill.getItemConsumeCount();
            if ((skill.getItemConsumeId() == item.getId()) && (left < command.count())) {
                player.tell(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
                return false;
            }
            // A skill of an item lets go of it, a skill of its own the player could cast without paying.
            if (player.getKnownSkill(skill.getId()) != null) {
                player.tell(ServerTextShown.builder(ServerText.CANNOT_DROP_WHILE_CASTING)
                        .skill(skill.getId(), skill.getLevel())
                        .build());
                return false;
            }
        }
        return true;
    }

    private static void takeOff(Player player, Item item) {
        for (Item takenOff : player.getInventory().unEquipItemInSlotAndRecord(item.getLocationSlot())) {
            takenOff.unChargeAllShots();
        }
        player.broadcastUserInfo();
        player.getInventory().show(true);
    }

    private static void report(Player player, Item dropped, DropItem command) {
        if (player.isGM()) {
            GMAudit.logAction(
                    player.getName() + " [" + player.getObjectId() + "]",
                    "Drop",
                    (player.getTarget() != null) ? player.getTarget().getName() : "no-target",
                    "(id: " + dropped.getId() + " name: " + dropped.getName() + " objId: "
                            + dropped.getObjectId() + " x: " + player.getX() + " y: " + player.getY() + " z: "
                            + player.getZ() + ")");
        }
        if ((dropped.getId() == Inventory.ADENA_ID) && (dropped.getCount() >= ADENA_WORTH_A_REPORT)) {
            final String report = "Character (" + player.getName() + ") has dropped (" + dropped.getCount()
                    + ")adena at (" + command.x() + "," + command.y() + "," + command.z() + ")";
            log.warn("{}", report);
            GmListTable.getInstance().broadcastMessageToGMs(report);
        }
    }
}
