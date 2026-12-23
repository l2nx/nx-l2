/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.ClanHallManager;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.shop.model.ShopWindow;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import java.util.Collection;
import java.util.List;
import java.util.function.ToLongFunction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** The windows of the shops, and who may deal at them. */
@Slf4j
@Component
public class Shops {
    /** The number of a list of a clan hall starts with the level of the function that offers it. */
    private static final int LISTS_PER_HALL_LEVEL = 100_000;

    // Not volatile: the bean exists before the world loop starts, and the loop's inbox hand-off publishes it.
    private static Shops instance;

    private final BuyListData lists;

    Shops(BuyListData lists) {
        this.lists = lists;
        instance = this;
    }

    /** For callers that are no beans. */
    public static Shops getInstance() {
        return instance;
    }

    /** @return {@code false} when the terms do not admit the player: the page of the NPC says why */
    public boolean open(Merchant merchant, Player player, int listId, ShopTerms terms) {
        ShopWindow.KEY.detach(player);
        final boolean admitted = terms.admit(player, merchant) && sellsNow(merchant, listId, terms);
        final BuyListHolder list = lists.getBuyList(listId);
        if ((list == null) || !list.isNpcAllowed(merchant.getId())) {
            log.warn("The NPC {} has no buy list {}", merchant.getId(), listId);
        } else if (admitted && !admitsKarma(player)) {
            player.tell(ServerText.SHOP_NOT_WITH_KARMA);
        } else if (admitted) {
            player.setInventoryBlockingStatus(true);
            NpcServices.open(player, NpcService.SHOP, merchant);
            show(
                    player,
                    ShopWindow.builder()
                            .terms(terms)
                            .list(list)
                            .taxPercent(taxPercent(merchant, terms))
                            .build());
        }
        player.tell(ActionCancelled.INSTANCE);
        return admitted;
    }

    public void openOfBoard(Player player) {
        openWithoutNpc(player, BoardAccess.SHOP_LIST, ShopTerms.BOARD);
    }

    public void openForGameMaster(Player gameMaster, int listId) {
        openWithoutNpc(gameMaster, listId, ShopTerms.GAME_MASTER);
        gameMaster.tell(ActionCancelled.INSTANCE);
    }

    private void openWithoutNpc(Player player, int listId, ShopTerms terms) {
        ShopWindow.KEY.detach(player);
        final BuyListHolder list = lists.getBuyList(listId);
        if (list == null) {
            log.warn("There is no buy list {}", listId);
            return;
        }
        show(player, ShopWindow.builder().terms(terms).list(list).build());
    }

    private void show(Player player, ShopWindow window) {
        ShopWindow.KEY.attach(player, window);
        final BuyListHolder list = window.list();
        player.tell(ShopOffersShown.builder()
                .listId(list.getListId())
                .adena(player.getAdena())
                .usedSlots(player.getInventory().getNonQuestSize())
                .listed(list.getProducts().size())
                .offers(list.getProducts().stream()
                        .filter(product -> (product.getCount() > 0) || !product.hasLimitedStock())
                        .map(product -> ShopOffersShown.Offer.builder()
                                .itemTemplateId(product.getItemId())
                                .count(product.getCount())
                                .price(ShopPrices.offer(product, window.taxPercent()))
                                .build())
                        .toList())
                .build());
        showSellList(player, false);
    }

    /** @param afterDeal whether a deal has just been made, which closes the window */
    public void showSellList(Player player, boolean afterDeal) {
        player.tell(ShopSellListShown.builder()
                .usedSlots(player.getInventory().getNonQuestSize())
                .items(rows(player.getInventory().getAvailableItems(false, false, false), ShopPrices::resale))
                .refund(player.hasRefund() ? rows(player.getRefund().getItems(), ShopPrices::refund) : List.of())
                .afterDeal(afterDeal)
                .build());
    }

    private static List<ShopSellListShown.Row> rows(Collection<Item> items, ToLongFunction<Item> price) {
        return items.stream()
                .map(item -> new ShopSellListShown.Row(ItemViews.of(item), price.applyAsLong(item)))
                .toList();
    }

    /**
     * Asked anew at each deal. A player who may not deal is told why. One whose window is out of date gets it as it is now.
     *
     * @return {@code null} when there is no deal
     */
    public ShopWindow windowForDeal(Player player, int listId) {
        final ShopWindow window = ShopWindow.KEY.get(player);
        if ((window == null) || (window.list().getListId() != listId)) {
            RefusalLog.write(player, ShopRefusal.LIST_NOT_SHOWN, "buy list " + listId);
            refuseDeal(player, ServerText.TALK_TO_THE_NPC_AGAIN);
            return null;
        }
        if (isLost(player, window)) {
            ShopWindow.KEY.detach(player);
            refuseDeal(player, ServerText.TALK_TO_THE_NPC_AGAIN);
            return null;
        }
        if (!admitsKarma(player)) {
            refuseDeal(player, ServerText.SHOP_NOT_WITH_KARMA);
            return null;
        }
        // What stands against a deal only for a while: a cast, a seat, an exchange.
        if (window.terms().hasNpc() && !NpcServices.serves(player, NpcService.SHOP)) {
            refuseDeal(player, ServerText.TALK_TO_THE_NPC_AGAIN);
            return null;
        }
        if (!window.terms().hasNpc() && !NpcVisits.admitWithoutNpc(player, window.terms())) {
            closeWindow(player);
            player.tell(ActionCancelled.INSTANCE);
            return null;
        }
        if (!isCurrent(player, window)) {
            showAnew(player, window);
            return null;
        }
        return window;
    }

    /** The player has left the merchant or lost the right to buy there. */
    private static boolean isLost(Player player, ShopWindow window) {
        final Merchant merchant = merchantOf(player, window);
        return NpcVisits.hasLeft(player, merchant, window.terms())
                || !window.terms().admit(player, merchant)
                || !sellsNow(merchant, window.list().getListId(), window.terms());
    }

    private static boolean admitsKarma(Player player) {
        return PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP || (player.getKarma() <= 0);
    }

    private static boolean sellsNow(Merchant merchant, int listId, ShopTerms terms) {
        return switch (terms) {
            case MERCENARIES ->
                SevenSigns.getInstance().isSealValidationPeriod()
                        && !merchant.getCastle().getSiege().isInProgress();
            case CLAN_HALL ->
                (merchant instanceof ClanHallManager manager)
                        && (manager.levelOfItemCreation() == (listId / LISTS_PER_HALL_LEVEL));
            default -> true;
        };
    }

    private boolean isCurrent(Player player, ShopWindow window) {
        return (lists.getBuyList(window.list().getListId()) == window.list())
                && (window.taxPercent() == taxPercent(merchantOf(player, window), window.terms()));
    }

    /** For a window that no longer shows what the shop offers. */
    public void showAnew(Player player, ShopWindow window) {
        // Shown over the old window, the new one would take over its locked buttons.
        closeWindow(player);
        player.tell(ServerText.STORE_HAS_CHANGED);
        final int listId = window.list().getListId();
        if (window.terms().hasNpc()) {
            open(merchantOf(player, window), player, listId, window.terms());
        } else {
            openWithoutNpc(player, listId, window.terms());
            player.tell(ActionCancelled.INSTANCE);
        }
    }

    /** @return {@code null} for a shop without an NPC, and when the NPC left the world */
    public static Merchant merchantOf(Player player, ShopWindow window) {
        return window.terms().hasNpc() && (NpcServices.npcOf(player, NpcService.SHOP) instanceof Merchant merchant)
                ? merchant
                : null;
    }

    private static int taxPercent(Merchant merchant, ShopTerms terms) {
        return (merchant == null) || (terms == ShopTerms.MERCENARIES)
                ? 0
                : merchant.getMpc().getTotalTax();
    }

    public static void refuseDeal(Player player, MessageKey reason) {
        closeWindow(player);
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }

    public static void refuseDeal(Player player, ServerText reason) {
        closeWindow(player);
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }

    /**
     * The client locks the buttons of its shop window at a press and frees them only when the window closes. Client 267
     * then says "Transaction completed." by itself, so the reason of a refusal is told after this. Without the items: a
     * refusal costs the same however full the bag is, and somebody may ask for one after another.
     */
    private static void closeWindow(Player player) {
        player.tell(ShopSellListShown.builder()
                .usedSlots(player.getInventory().getNonQuestSize())
                .items(List.of())
                .refund(List.of())
                .afterDeal(true)
                .build());
    }

    public static void refuse(Player player, MessageKey reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }

    static void refuse(Player player, ServerText reason) {
        player.tell(reason);
        player.tell(ActionCancelled.INSTANCE);
    }
}
