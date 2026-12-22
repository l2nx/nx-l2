/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.inventory.Casts;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.GMAudit;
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
        if (player.isDead() || !player.getClient().getFloodProtectors().canDropItem()) {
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
                || (Math.abs(command.z() - player.getZ()) > REACH_UP_OR_DOWN)) {
            player.tell(MessageKey.YOU_CANNOT_DISCARD_SOMETHING_THAT_FAR_AWAY_FROM_YOU);
            return;
        }
        if (!player.getInventory().canManipulateWithItemId(item.getId())) {
            player.tell(ServerText.CANNOT_USE_ITEM);
            return;
        }
        if (item.isEquipped()) {
            takeOff(player, item);
        }
        final Item dropped = player.dropItem(
                ItemProcessType.DROP,
                command.itemHandle(),
                command.count(),
                command.x(),
                command.y(),
                command.z(),
                null,
                false,
                false);
        if (dropped == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        report(player, dropped, command);
    }

    private static boolean mayDiscard(Player player, Item item, DropItem command) {
        final boolean restrictionsLifted = player.isGM() && GeneralConfig.GM_TRADE_RESTRICTED_ITEMS;
        if ((item == null)
                || (command.count() == 0)
                || !player.validateItemManipulation(command.itemHandle(), ItemProcessType.DROP)
                || (!GeneralConfig.ALLOW_DISCARDITEM && !player.isGM())
                || (!item.isDropable() && !restrictionsLifted)
                || ((item.getItemType() == EtcItemType.PET_COLLAR) && player.havePetInvItems())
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
                || ((PlayerConfig.PLAYER_SPAWN_PROTECTION > 0) && player.isInvul() && !player.isGM())) {
            player.tell(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
            return false;
        }
        if ((command.count() < 0) || (!item.isStackable() && (command.count() > 1))) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "Character " + player.getName() + " of account " + player.getAccountName() + " tried to drop "
                            + command.count() + " of the item " + command.itemHandle(),
                    GeneralConfig.DEFAULT_PUNISH);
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
        for (Skill skill : Casts.of(player).toList()) {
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
                    "(id: " + dropped.getId() + " name: " + dropped.getItemName() + " objId: "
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
