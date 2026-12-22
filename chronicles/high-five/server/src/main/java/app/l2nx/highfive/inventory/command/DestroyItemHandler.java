/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.inventory.Casts;
import app.l2nx.highfive.inventory.WornItems;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.trade.PrivateStores;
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
                punish(player, command);
            }
            return;
        }
        if (!player.getClient().getFloodProtectors().canPerformTransaction()) {
            player.tell(ServerText.DESTROYING_TOO_FAST);
            return;
        }
        if (Exchanges.isBusy(player) || PrivateStores.isOpen(player)) {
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
            punish(player, command);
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
        if ((item == null) || EnchantWindows.holds(player, item.getObjectId()) || Casts.areUsingUp(player, item)) {
            return MessageKey.ITEM_CANNOT_BE_DESTROYED;
        }
        if (GeneralConfig.DESTROY_ALL_ITEMS || !isIndestructible(player, item)) {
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
                || (player.isMounted() && (player.getMountObjectID() == collar.getObjectId()));
    }

    private static void destroy(Player player, Item item, long count) {
        final Item destroyed = player.getInventory().destroyItem(ItemProcessType.DESTROY, item, count, player, null);
        if (destroyed == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        player.tell(
                count > 1
                        ? MessageShown.builder(MessageKey.S2_S1_HAS_DISAPPEARED)
                                .item(destroyed.getId())
                                .number(count)
                                .build()
                        : MessageShown.builder(MessageKey.S1_HAS_DISAPPEARED)
                                .item(destroyed.getId())
                                .build());
    }

    private static void punish(Player player, DestroyItem command) {
        PunishmentManager.handleIllegalPlayerAction(
                player,
                "Character " + player.getName() + " of account " + player.getAccountName() + " tried to destroy "
                        + command.count() + " of the item " + command.itemHandle(),
                GeneralConfig.DEFAULT_PUNISH);
        player.tell(ActionCancelled.INSTANCE);
    }
}
