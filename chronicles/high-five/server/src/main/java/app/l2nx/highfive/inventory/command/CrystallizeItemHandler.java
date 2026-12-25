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
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.RefusalLog;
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
            RefusalLog.write(player, ImpossibleRequest.CRYSTALLIZE_COUNT, command);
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
                && (GameSettings.AUGMENTATION.get().destroyable() || !item.isAugmented())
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
                        Transfer.of(item, count, player.getInventory(), null),
                        Transfer.give(crystalId, crystals, player.getInventory())),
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
        player.tell(Items.earned(crystalId, crystals));
        player.broadcastUserInfo();
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}
