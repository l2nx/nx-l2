/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.exchange.view.ExchangeConfirmed;
import app.l2nx.highfive.exchange.view.ExchangeOpened;
import app.l2nx.highfive.exchange.view.ItemOffered;
import app.l2nx.highfive.exchange.view.PartnerConfirmed;
import app.l2nx.highfive.exchange.view.PartnerOfferedItem;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Refusal;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.springframework.stereotype.Component;

/** The hand-to-hand exchange of two characters. Both carry the same object, which is detached from both when it ends. */
@Component
public class Exchanges implements PlayerLifecycle {
    static final ComponentKey<Exchange> EXCHANGE = ComponentKey.of(Exchange.class);

    private static final ComponentKey<NoRequests> NO_REQUESTS = ComponentKey.of(NoRequests.class);

    private static final int CHECK_SECONDS = 1;

    public static boolean isOpen(Player player) {
        return EXCHANGE.get(player) != null;
    }

    /**
     * An exchange is open or may be about to: no other deal with items. An invitation into a clan or a party is no reason,
     * or anybody could keep a player from their own items.
     */
    public static boolean isBusy(Player player) {
        return isOpen(player) || (player.getActiveRequester() != null) || player.isRequestRunning();
    }

    public static boolean isRefusing(Player player) {
        return NO_REQUESTS.get(player) != null;
    }

    public static void refuse(Player player, boolean refusing) {
        if (refusing) {
            NO_REQUESTS.attach(player, new NoRequests());
        } else {
            NO_REQUESTS.detach(player);
        }
    }

    /** Only for two players without an open exchange. */
    public static void open(Player asking, Player asked) {
        final Exchange exchange = new Exchange(new Side(asking.getObjectId()), new Side(asked.getObjectId()));
        EXCHANGE.attach(asking, exchange);
        EXCHANGE.attach(asked, exchange);
        exchange.setCheck(WorldPartition.loop()
                .scheduleAtFixedRate(() -> cancelIfBroken(exchange), CHECK_SECONDS, CHECK_SECONDS, TimeUnit.SECONDS));
        show(asking, asked);
        show(asked, asking);
    }

    /** Ends the exchange of this player, if one is open: both are told that this player has cancelled it. */
    public static void cancel(Player player) {
        final Exchange exchange = EXCHANGE.get(player);
        if (exchange == null) {
            return;
        }
        final Player partner = partnerOf(exchange, player);
        close(exchange, false);
        tellAbout(player, MessageKey.C1_HAS_CANCELLED_THE_TRADE, player);
        tellAbout(partner, MessageKey.C1_HAS_CANCELLED_THE_TRADE, player);
    }

    public static void offer(Player player, int handle, long count) {
        final Exchange exchange = EXCHANGE.get(player);
        if ((exchange == null) || cancelIfBroken(exchange)) {
            return;
        }
        if (exchange.isAnyConfirmed()) {
            tell(player, MessageKey.YOU_MAY_NO_LONGER_ADJUST_ITEMS_IN_THE_TRADE_BECAUSE_THE_TRADE_HAS_BEEN_CONFIRMED);
            return;
        }
        final Side side = exchange.sideOf(player.getObjectId());
        if (side.isOffering(handle) || (count < 1) || !mayGive(player, handle, count)) {
            tell(player, MessageKey.NOTHING_HAPPENED);
            return;
        }
        final Item item = player.getInventory().getItemByObjectId(handle);
        final ItemView offered = ItemViews.of(item).toBuilder().count(count).build();
        side.getOffers().add(offered);
        player.getPort().emit(new ItemOffered(offered, item.getCount() - count));
        partnerOf(exchange, player).getPort().emit(new PartnerOfferedItem(offered));
    }

    public static void confirm(Player player) {
        final Exchange exchange = EXCHANGE.get(player);
        if ((exchange == null) || cancelIfBroken(exchange)) {
            return;
        }
        final Side side = exchange.sideOf(player.getObjectId());
        if (side.isConfirmed()) {
            return;
        }
        side.setConfirmed(true);
        final Player partner = partnerOf(exchange, player);
        if (exchange.sideOf(partner.getObjectId()).isConfirmed()) {
            settle(exchange, player, partner);
        } else {
            tellAbout(partner, MessageKey.C1_HAS_CONFIRMED_THE_TRADE, player);
            partner.getPort().emit(new PartnerConfirmed());
            player.getPort().emit(new ExchangeConfirmed());
        }
    }

    @Override
    public void leaving(Player player) {
        cancel(player);
    }

    /** @return {@code true} when the exchange may not go on and has been ended for both */
    private static boolean cancelIfBroken(Exchange exchange) {
        final Player first = World.getPlayer(exchange.getFirst().getPlayer());
        final Player second = World.getPlayer(exchange.getSecond().getPlayer());
        if (!canGoOn(first, exchange.getFirst())) {
            cancel(first);
            return true;
        }
        if (!canGoOn(second, exchange.getSecond())) {
            cancel(second);
            return true;
        }
        if (!ExchangeRules.areTogether(first, second)) {
            close(exchange, false);
            tell(first, MessageKey.YOUR_TARGET_IS_OUT_OF_RANGE);
            tell(second, MessageKey.YOUR_TARGET_IS_OUT_OF_RANGE);
            return true;
        }
        return false;
    }

    private static boolean canGoOn(Player player, Side side) {
        return (ExchangeRules.obstacleOf(player) == null)
                && side.getOffers().stream().allMatch(offered -> isStillOffered(player, offered));
    }

    /** Whether the player can still give what both have seen in the window. */
    private static boolean isStillOffered(Player player, ItemView offered) {
        if (!mayGive(player, offered.handle(), offered.count())) {
            return false;
        }
        final ItemView now = ItemViews.of(player.getInventory().getItemByObjectId(offered.handle()));
        return (now.enchantLevel() == offered.enchantLevel())
                && Objects.equals(now.augmentation(), offered.augmentation())
                && Objects.equals(now.elements(), offered.elements());
    }

    /** Only what the window has listed for the player, see {@link #show}. */
    private static boolean mayGive(Player player, int handle, long count) {
        final Item item = player.checkItemManipulation(handle, count, "exchange");
        return (item != null)
                && item.isAvailable(player, true, mayGiveUntradeable(player))
                && player.getInventory().canManipulateWithItemId(item.getId());
    }

    private static boolean mayGiveUntradeable(Player player) {
        return player.isGM() && GeneralConfig.GM_TRADE_RESTRICTED_ITEMS;
    }

    private static void settle(Exchange exchange, Player player, Player partner) {
        final List<ItemView> given = exchange.sideOf(player.getObjectId()).getOffers();
        final List<ItemView> received = exchange.sideOf(partner.getObjectId()).getOffers();
        final List<Transfer> deal = new ArrayList<>(given.size() + received.size());
        addTo(deal, given, player, partner);
        addTo(deal, received, partner, player);
        final Refusal refusal = ItemTransfers.transfer(ItemProcessType.TRANSFER, deal, player, partner);
        if (refusal == null) {
            // The client loses a part of the changes when the window closes.
            player.getInventory().showLater();
            partner.getInventory().showLater();
        }
        close(exchange, refusal == null);
        final MessageKey outcome = refusal == null ? MessageKey.YOUR_TRADE_WAS_SUCCESSFUL : refusal.message();
        tell(player, outcome);
        tell(partner, outcome);
    }

    private static void addTo(List<Transfer> deal, List<ItemView> items, Player giver, Player receiver) {
        for (ItemView item : items) {
            deal.add(Transfer.of(
                    giver.getInventory().getItemByObjectId(item.handle()),
                    item.count(),
                    giver.getInventory(),
                    receiver.getInventory()));
        }
    }

    private static void close(Exchange exchange, boolean done) {
        exchange.getCheck().cancel(false);
        for (Side side : List.of(exchange.getFirst(), exchange.getSecond())) {
            final Player player = World.getPlayer(side.getPlayer());
            EXCHANGE.detach(player);
            player.getPort().emit(new ExchangeClosed(done));
        }
    }

    private static Player partnerOf(Exchange exchange, Player player) {
        final Side side = exchange.sideOf(player.getObjectId());
        return World.getPlayer((side == exchange.getFirst() ? exchange.getSecond() : exchange.getFirst()).getPlayer());
    }

    private static void show(Player player, Player partner) {
        tellAbout(player, MessageKey.YOU_BEGIN_TRADING_WITH_C1, partner);
        final List<ItemView> items =
                player.getInventory().getAvailableItems(true, mayGiveUntradeable(player), false).stream()
                        .map(ItemViews::of)
                        .toList();
        player.getPort().emit(new ExchangeOpened(seenBy(player, partner), items));
    }

    private static ExchangeOpened.Partner seenBy(Player player, Player partner) {
        return ExchangeOpened.Partner.builder()
                .handle(partner.getObjectId())
                .level(partner.getLevel())
                .friend(player.isFriend(partner.getObjectId()))
                .clanMate((player.getClanId() != 0) && (player.getClanId() == partner.getClanId()))
                .ally((player.getAllyId() != 0) && (player.getAllyId() == partner.getAllyId()))
                .build();
    }

    private static void tell(Player player, MessageKey message) {
        player.getPort().emit(MessageShown.of(message));
    }

    private static void tellAbout(Player player, MessageKey message, Player other) {
        player.getPort().emit(ExchangeRefusals.about(message, other));
    }

    /** The player wants no requests. */
    private record NoRequests() {}

    /** Both players are in the world while it is open: a player who leaves ends it. */
    @Getter
    @RequiredArgsConstructor
    static final class Exchange {
        private final Side first;
        private final Side second;
        /** Asks every second whether the exchange may go on. */
        @Setter
        private ScheduledFuture<?> check;

        Side sideOf(int player) {
            return first.getPlayer() == player ? first : second;
        }

        boolean isAnyConfirmed() {
            return first.isConfirmed() || second.isConfirmed();
        }
    }

    /** What one of the two gives. */
    @Getter
    @RequiredArgsConstructor
    static final class Side {
        private final int player;
        /** What both windows have shown; the count is the offered amount. */
        private final List<ItemView> offers = new ArrayList<>();

        @Setter
        private boolean confirmed;

        boolean isOffering(int handle) {
            return offers.stream().anyMatch(offered -> offered.handle() == handle);
        }
    }
}
