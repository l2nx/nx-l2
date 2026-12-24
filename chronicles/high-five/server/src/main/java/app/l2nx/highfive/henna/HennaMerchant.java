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
package app.l2nx.highfive.henna;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.henna.view.DrawnHennasShown;
import app.l2nx.highfive.henna.view.HennaOffersShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown.BaseStats;
import app.l2nx.highfive.henna.view.HennaPrice;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import java.util.List;
import java.util.Optional;

/** What a player sees, pays and gets at a symbol maker, who has been asked already. */
public final class HennaMerchant {
    private HennaMerchant() {}

    public static void showOffers(Player player) {
        player.tell(new HennaOffersShown(
                player.getAdena(),
                HennaData.getInstance().getHennaList(player.getPlayerClass()).stream()
                        .filter(henna -> player.getInventory().getItemByItemId(henna.getDyeItemId()) != null)
                        .map(henna -> price(player, henna, false))
                        .toList()));
    }

    public static void showDrawn(Player player) {
        player.tell(new DrawnHennasShown(
                player.getAdena(),
                Hennas.getInstance().drawnOn(player).stream()
                        .map(henna -> price(player, henna, true))
                        .toList()));
    }

    /** @param erased whether it is to be erased, not drawn */
    public static void preview(Player player, int hennaId, boolean erased) {
        final Henna henna = HennaData.getInstance().getHenna(hennaId);
        if (henna == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        final int change = erased ? -1 : 1;
        player.tell(HennaPreviewShown.builder()
                .erased(erased)
                .price(price(player, henna, erased))
                .adena(player.getAdena())
                .now(BaseStats.builder()
                        .str(player.getSTR())
                        .con(player.getCON())
                        .dex(player.getDEX())
                        .intel(player.getINT())
                        .wit(player.getWIT())
                        .men(player.getMEN())
                        .build())
                .then(BaseStats.builder()
                        .str(player.getSTR() + change * henna.getStatSTR())
                        .con(player.getCON() + change * henna.getStatCON())
                        .dex(player.getDEX() + change * henna.getStatDEX())
                        .intel(player.getINT() + change * henna.getStatINT())
                        .wit(player.getWIT() + change * henna.getStatWIT())
                        .men(player.getMEN() + change * henna.getStatMEN())
                        .build())
                .build());
    }

    public static void draw(Player player, int hennaId) {
        if (Hennas.getInstance().freeSlots(player) == 0) {
            refuse(player, MessageKey.NO_SLOT_EXISTS_TO_DRAW_THE_SYMBOL);
            return;
        }
        final Henna henna = HennaData.getInstance().getHenna(hennaId);
        if (henna == null) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        final List<ItemHolder> price = List.of(
                new ItemHolder(henna.getDyeItemId(), henna.getWearCount()),
                new ItemHolder(Inventory.ADENA_ID, henna.getWearFee()));
        if (!henna.isAllowedClass(player.getPlayerClass())
                || !Items.chargeAll(ItemProcessType.FEE, player, price, Talks.npcOf(player))) {
            refuse(player, MessageKey.THE_SYMBOL_CANNOT_BE_DRAWN);
            return;
        }
        Hennas.getInstance().draw(player, henna);
        player.tell(MessageKey.THE_SYMBOL_HAS_BEEN_ADDED);
    }

    public static void erase(Player player, int hennaId) {
        final Optional<Henna> drawn = Hennas.getInstance().drawnOn(player).stream()
                .filter(henna -> henna.getDyeId() == hennaId)
                .findFirst();
        if (drawn.isEmpty()) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (!ItemTransfers.take(
                ItemProcessType.FEE, player, Inventory.ADENA_ID, drawn.get().getCancelFee(), player)) {
            refuse(player, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }
        Hennas.getInstance().erase(player, drawn.get());
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }

    private static HennaPrice price(Player player, Henna henna, boolean erased) {
        return HennaPrice.builder()
                .hennaId(henna.getDyeId())
                .dyeTemplateId(henna.getDyeItemId())
                .dyes(erased ? henna.getCancelCount() : henna.getWearCount())
                .dyesHeld(player.getInventory().getInventoryItemCount(henna.getDyeItemId(), -1))
                .fee(erased ? henna.getCancelFee() : henna.getWearFee())
                .allowed(henna.isAllowedClass(player.getPlayerClass()))
                .build();
    }
}
