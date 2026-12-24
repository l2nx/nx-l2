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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class CrystallizeItemHandler implements ContextCommandHandler<Player, CrystallizeItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, CrystallizeItem command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.CRYSTALLIZING_TOO_FAST);
            return;
        }
        if (command.count() < 1) {
            PunishmentManager.handleIllegalPlayerAction(
                    player,
                    "Character " + player.getName() + " of account " + player.getAccountName()
                            + " tried to crystallize " + command.count() + " of the item " + command.itemHandle(),
                    GeneralConfig.DEFAULT_PUNISH);
            return;
        }
        if (PrivateStores.isOpen(player)) {
            player.tell(
                    MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
            return;
        }
        final int skillLevel = player.getSkillLevel(CommonSkill.CRYSTALLIZE.getId());
        if (skillLevel <= 0) {
            refuse(player, MessageKey.YOU_MAY_NOT_CRYSTALLIZE_THIS_ITEM_YOUR_CRYSTALLIZATION_SKILL_LEVEL_IS_TOO_LOW);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(command.itemHandle());
        if ((item == null) || !canTurnIntoCrystals(item)) {
            player.tell(ActionCancelled.INSTANCE);
        } else if (!player.getInventory().canManipulateWithItemId(item.getId())) {
            player.tell(ServerText.CANNOT_USE_ITEM);
        } else if (skillLevel < levelFor(item.getTemplate().getCrystalTypePlus())) {
            refuse(player, MessageKey.YOU_MAY_NOT_CRYSTALLIZE_THIS_ITEM_YOUR_CRYSTALLIZATION_SKILL_LEVEL_IS_TOO_LOW);
        } else {
            crystallize(player, item, Math.min(command.count(), item.getCount()));
        }
    }

    private static boolean canTurnIntoCrystals(Item item) {
        final ItemTemplate template = item.getTemplate();
        return !item.isHeroItem()
                && !item.isShadowItem()
                && !item.isTimeLimitedItem()
                && (PlayerConfig.ALT_ALLOW_AUGMENT_DESTROY || !item.isAugmented())
                && template.isCrystallizable()
                && (template.getCrystalCount() > 0)
                && (template.getCrystalType() != CrystalType.NONE);
    }

    private static int levelFor(CrystalType grade) {
        return switch (grade) {
            case C -> 2;
            case B -> 3;
            case A -> 4;
            case S -> 5;
            default -> 1;
        };
    }

    private static void crystallize(Player player, Item item, long count) {
        final boolean worn = item.isEquipped();
        final int enchantLevel = item.getEnchantLevel();
        final int crystalId = item.getTemplate().getCrystalItemId();
        final int crystals = item.getCrystalCount();
        final Refusal refusal = ItemTransfers.transfer(
                ItemProcessType.COMPENSATE,
                List.of(
                        Transfer.of(item, count, player.getInventory(), null)),
                player,
                null);
        if (refusal != null) {
            refuse(player, refusal.message());
            return;
        }

        if (worn && (enchantLevel > 0)) {
            player.tell(MessageShown.builder(MessageKey.THE_EQUIPMENT_S1_S2_HAS_BEEN_REMOVED)
                    .number(enchantLevel)
                    .item(item.getId())
                    .build());
        } else if (worn) {
            player.tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_DISARMED)
                    .item(item.getId())
                    .build());
        }
        player.tell(MessageShown.builder(MessageKey.S1_HAS_BEEN_CRYSTALLIZED)
                .item(item.getId())
                .build());
        app.l2nx.highfive.partition.WorldPartition.loop().schedule(() -> ItemTransfers.give(ItemProcessType.COMPENSATE, player, crystalId, crystals, null), 3, java.util.concurrent.TimeUnit.SECONDS);
        player.tell(Items.earned(crystalId, crystals));
        player.broadcastUserInfo();
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}
