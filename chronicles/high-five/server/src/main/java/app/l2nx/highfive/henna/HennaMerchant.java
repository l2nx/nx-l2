/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.HennaData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Henna;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.henna.view.DrawnHennasShown;
import app.l2nx.highfive.henna.view.HennaOffersShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown;
import app.l2nx.highfive.henna.view.HennaPreviewShown.BaseStats;
import app.l2nx.highfive.henna.view.HennaPrice;
import app.l2nx.highfive.henna.view.HennaPrice.HennaPriceBuilder;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PunishmentManager;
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
                        .map(henna -> priceOfDrawing(player, henna))
                        .toList()));
    }

    public static void showDrawn(Player player) {
        player.tell(new DrawnHennasShown(
                player.getAdena(),
                Hennas.getInstance().drawnOn(player).stream()
                        .map(henna -> priceOfErasing(player, henna))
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
                .price(erased ? priceOfErasing(player, henna) : priceOfDrawing(player, henna))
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
        if (!henna.isAllowedClass(player.getPlayerClass())) {
            refuse(player, MessageKey.THE_SYMBOL_CANNOT_BE_DRAWN);
            if (!player.isGM()) {
                PunishmentManager.handleIllegalPlayerAction(
                        player, player + " tried to draw a henna of another class", GeneralConfig.DEFAULT_PUNISH);
            }
            return;
        }
        final List<ItemHolder> price = List.of(
                new ItemHolder(henna.getDyeItemId(), henna.getWearCount()),
                new ItemHolder(Inventory.ADENA_ID, henna.getWearFee()));
        if (!Items.chargeAll(ItemProcessType.FEE, player, price, Talks.npcOf(player))) {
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
        if (player.getAdena() < drawn.get().getCancelFee()) {
            refuse(player, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
            return;
        }
        Hennas.getInstance().erase(player, drawn.get());
    }

    private static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }

    private static HennaPrice priceOfDrawing(Player player, Henna henna) {
        return price(player, henna)
                .dyes(henna.getWearCount())
                .fee(henna.getWearFee())
                .build();
    }

    private static HennaPrice priceOfErasing(Player player, Henna henna) {
        return price(player, henna)
                .dyes(henna.getCancelCount())
                .fee(henna.getCancelFee())
                .build();
    }

    private static HennaPriceBuilder price(Player player, Henna henna) {
        return HennaPrice.builder()
                .hennaId(henna.getDyeId())
                .dyeTemplateId(henna.getDyeItemId())
                .dyesHeld(player.getInventory().getInventoryItemCount(henna.getDyeItemId(), -1))
                .allowed(henna.isAllowedClass(player.getPlayerClass()));
    }
}
