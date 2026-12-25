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
package app.l2nx.highfive.warehouse;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.warehouse.view.DepositShown;
import app.l2nx.highfive.warehouse.view.WithdrawalShown;
import java.util.Collection;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * Which warehouse a player uses. The client does not tell when it closes the window, so the last one opened stays open;
 * the right to it and what it holds are checked again at every deposit and withdrawal.
 */
public final class Warehouses {
    private static final ComponentKey<OpenWarehouse> OPEN_WAREHOUSE = ComponentKey.of(OpenWarehouse.class);

    private Warehouses() {}

    public static void showDeposit(Player player, WarehouseKind kind) {
        if (!open(player, kind, WarehouseRights.refusalToDeposit(player, kind))) {
            return;
        }
        player.setInventoryBlockingStatus(true);
        final boolean own = kind == WarehouseKind.OWN;
        player.getPort()
                .emit(new DepositShown(
                        kind,
                        player.getAdena(),
                        views(player.getInventory().getAvailableItems(true, own, false).stream()
                                .filter(item -> item.isDepositable(own))
                                .toList())));
    }

    public static void showWithdrawal(Player player, WarehouseKind kind) {
        showWithdrawal(player, kind, UnaryOperator.identity());
    }

    /** @param chosen which of the items the window lists, and in which order */
    static void showWithdrawal(Player player, WarehouseKind kind, UnaryOperator<Stream<Item>> chosen) {
        if (openForWithdrawal(player, kind)) {
            player.getPort()
                    .emit(new WithdrawalShown(
                            kind,
                            player.getAdena(),
                            player.getInventory().getNonQuestSize(),
                            chosen.apply(containerOf(player, kind).getItems().stream())
                                    .map(ItemViews::of)
                                    .toList()));
        }
    }

    /**
     * Without the window.
     *
     * @return {@code false} when there is nothing to show; the player knows why, or is busy with an enchantment
     */
    private static boolean openForWithdrawal(Player player, WarehouseKind kind) {
        if (!open(player, kind, WarehouseRights.refusalToLook(player, kind))) {
            return false;
        }
        final ItemContainer warehouse = containerOf(player, kind);
        if (warehouse.getSize() == 0) {
            tell(player, MessageKey.YOU_HAVE_NOT_DEPOSITED_ANY_ITEMS_IN_YOUR_WAREHOUSE);
            return false;
        }
        return true;
    }

    /** The warehouse of a clan only for a member of one. */
    public static ItemContainer containerOf(Player player, WarehouseKind kind) {
        return switch (kind) {
            case OWN -> player.getWarehouse();
            case CLAN -> player.getClan().getWarehouse();
            case FREIGHT -> player.getFreight();
        };
    }

    /** @return the warehouse in use, {@code null} when the player may not deposit into it now */
    public static WarehouseKind kindToDepositInto(Player player) {
        final WarehouseKind kind = kindInUse(player);
        // Freight only comes from other characters.
        if ((kind == null) || (kind == WarehouseKind.FREIGHT)) {
            return null;
        }
        // What the player has offered in an exchange must stay in the inventory.
        if (Exchanges.isOpen(player)) {
            tell(player, MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
            return null;
        }
        return isRefused(player, WarehouseRights.refusalToDeposit(player, kind)) ? null : kind;
    }

    /** @return the warehouse in use, {@code null} when the player may not withdraw from it now */
    public static WarehouseKind kindToWithdrawFrom(Player player) {
        final WarehouseKind kind = kindInUse(player);
        return (kind == null) || isRefused(player, WarehouseRights.refusalToWithdraw(player, kind)) ? null : kind;
    }

    private static boolean open(Player player, WarehouseKind kind, MessageKey refusal) {
        player.getPort().emit(ActionCancelled.INSTANCE);
        if (EnchantWindows.isEnchanting(player) || isRefused(player, refusal)) {
            return false;
        }
        Exchanges.cancel(player);
        OPEN_WAREHOUSE.attach(player, new OpenWarehouse(kind));
        return true;
    }

    /** @return {@code null} when no window was opened, or the player may use none now and has been told why */
    private static WarehouseKind kindInUse(Player player) {
        final OpenWarehouse open = OPEN_WAREHOUSE.get(player);
        if (open == null) {
            return null;
        }
        final Npc keeper = Talks.npcOf(player);
        if (((keeper == null) || !keeper.isWarehouse() || !keeper.canInteract(player)) && !player.isGM()) {
            tell(player, MessageKey.YOU_FAILED_AT_SENDING_THE_PACKAGE_BECAUSE_YOU_ARE_TOO_FAR_FROM_THE_WAREHOUSE);
            return null;
        }
        if ((open.kind() != WarehouseKind.OWN) && !player.getAccessLevel().allowTransaction()) {
            player.tell(ServerText.TRANSACTIONS_DISABLED);
            return null;
        }
        // The item to enchant is not protected like the scroll and could leave the inventory.
        if (EnchantWindows.isScrollOpen(player)) {
            EnchantWindows.cancelScroll(player);
            return null;
        }
        if (!PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_USE_WAREHOUSE && (Karma.of(player) > 0)) {
            player.tell(ServerText.CANNOT_USE_WAREHOUSE_WHILE_CHAOTIC);
            return null;
        }
        return open.kind();
    }

    private static boolean isRefused(Player player, MessageKey refusal) {
        if (refusal != null) {
            tell(player, refusal);
        }
        return refusal != null;
    }

    private static List<ItemView> views(Collection<Item> items) {
        return items.stream().map(ItemViews::of).toList();
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }

    private record OpenWarehouse(WarehouseKind kind) {}
}
