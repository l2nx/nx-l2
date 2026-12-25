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
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.WornItems;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.PacketLimit;
import org.springframework.stereotype.Component;

@Component
class DestroyItemHandler implements ContextCommandHandler<Player, DestroyItem> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, DestroyItem command) {
        if (command.count() < 1) {
            player.tell(MessageKey.YOU_CANNOT_DESTROY_IT_BECAUSE_THE_NUMBER_IS_INCORRECT);
            if (command.count() < 0) {
                refuse(player, command);
            }
            return;
        }
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION)) {
            player.tell(ServerText.DESTROYING_TOO_FAST);
            return;
        }
        if (Exchanges.isOpen(player) || PrivateStores.isOpen(player)) {
            player.tell(
                    MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(command.itemHandle());
        final MessageKey refusal = refusalOf(player, item);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        if (!item.isStackable() && (command.count() > 1)) {
            refuse(player, command);
            return;
        }
        if (!player.getInventory().canManipulateWithItemId(item.getId())) {
            player.tell(ServerText.CANNOT_USE_ITEM);
            return;
        }
        if (item.getTemplate().isPetItem() && isPetOut(player, item)) {
            player.tell(MessageKey.AS_YOUR_PET_IS_CURRENTLY_OUT_ITS_SUMMONING_ITEM_CANNOT_BE_DESTROYED);
            return;
        }
        if (item.isEquipped()) {
            WornItems.takeOff(player, item);
        }
        destroy(player, item, Math.min(command.count(), item.getCount()));
    }

    /** @return {@code null} when nothing keeps the item from being destroyed */
    private static MessageKey refusalOf(Player player, Item item) {
        if ((item == null)
                || EnchantWindows.holds(player, item.getObjectId())
                || Casts.areUsingUp(player, item.getId())) {
            return MessageKey.ITEM_CANNOT_BE_DESTROYED;
        }
        if (GameSettings.ITEM.get().destroyingAnything() || !isIndestructible(player, item)) {
            return null;
        }
        return item.isHeroItem() ? MessageKey.HERO_WEAPONS_CANNOT_BE_DESTROYED : MessageKey.ITEM_CANNOT_BE_DESTROYED;
    }

    private static boolean isIndestructible(Player player, Item item) {
        return (!player.isGM() && !item.isDestroyable())
                || CursedWeaponsManager.getInstance().isCursed(item.getId());
    }

    private static boolean isPetOut(Player player, Item collar) {
        final Summon summon = player.getSummon();
        return ((summon != null) && (summon.getControlObjectId() == collar.getObjectId()))
                || Mounts.isCalledWith(player, collar.getObjectId());
    }

    private static void destroy(Player player, Item item, long count) {
        if (!Items.charge(ItemProcessType.DESTROY, player, item, count, null)) {
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    private static void refuse(Player player, DestroyItem command) {
        RefusalLog.write(player, ImpossibleRequest.DESTROY_COUNT, command);
        player.tell(ActionCancelled.INSTANCE);
    }
}
