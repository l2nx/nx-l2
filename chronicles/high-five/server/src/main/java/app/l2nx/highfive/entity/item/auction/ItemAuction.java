/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.entity.item.auction;

import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ItemAuctionAggregate;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.model.BidOfAuction;
import app.l2nx.highfive.repository.auction.model.ItemAuctionBidRow;
import app.l2nx.highfive.repository.auction.model.ItemAuctionRow;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * @author Forsaiken
 */
@SingleWriter
public class ItemAuction {

    private static final long ENDING_TIME_EXTEND_5 = TimeUnit.MILLISECONDS.convert(5, TimeUnit.MINUTES);
    private static final long ENDING_TIME_EXTEND_3 = TimeUnit.MILLISECONDS.convert(3, TimeUnit.MINUTES);

    private final int auctionId;

    private final int instanceId;

    private final UUID persistentId;

    private final long startingTime;

    private long endingTime;

    private final AuctionItem auctionItem;
    private final List<ItemAuctionBid> auctionBids;

    private ItemAuctionState auctionState;

    private ItemAuctionExtendState scheduledAuctionEndingExtendState;

    private ItemAuctionExtendState auctionEndingExtendState;

    private final ItemInfo itemInfo;

    private ItemAuctionBid highestBid;

    private int lastBidPlayerObjId;

    // The only one whose bid is not given back after the end; null when nobody has won or the character is deleted.
    private Integer winnerId;

    // The bidding has ended and the finish transaction writes FINISHED: until it commits, saves keep the stored state.
    private boolean finishPending;

    public ItemAuction(int auctionId, int instanceId, long startingTime, long endingTime, AuctionItem auctionItem) {
        this(
                auctionId,
                instanceId,
                startingTime,
                endingTime,
                auctionItem,
                new ArrayList<>(),
                ItemAuctionState.CREATED,
                null);
    }

    public ItemAuction(
            int auctionId,
            int instanceId,
            long startingTime,
            long endingTime,
            AuctionItem auctionItem,
            List<ItemAuctionBid> auctionBids,
            ItemAuctionState auctionState,
            Integer winnerId) {
        this.auctionId = auctionId;
        this.instanceId = instanceId;
        persistentId = AggregateIds.named(ItemAuctionAggregate.TYPE, instanceId);
        this.startingTime = startingTime;
        this.endingTime = endingTime;
        this.auctionItem = auctionItem;
        this.auctionBids = auctionBids;
        this.auctionState = auctionState;
        this.winnerId = winnerId;
        scheduledAuctionEndingExtendState = ItemAuctionExtendState.INITIAL;
        auctionEndingExtendState = ItemAuctionExtendState.INITIAL;

        final Item item = this.auctionItem.createNewItemInstance();
        itemInfo = new ItemInfo(item);
        LiveItems.remove(item);

        highestBid = highest(this.auctionBids);
        ItemAuctionManager.getInstance().hold(this);
    }

    private static ItemAuctionBid highest(List<ItemAuctionBid> bids) {
        ItemAuctionBid highest = null;
        for (ItemAuctionBid bid : bids) {
            if (!bid.isCanceled() && ((highest == null) || (highest.getLastBid() < bid.getLastBid()))) {
                highest = bid;
            }
        }
        return highest;
    }

    public int getAuctionId() {
        WorldPartition.assertOwner();
        return auctionId;
    }

    public int getInstanceId() {
        WorldPartition.assertOwner();
        return instanceId;
    }

    public long getStartingTime() {
        WorldPartition.assertOwner();
        return startingTime;
    }

    public long getEndingTime() {
        WorldPartition.assertOwner();
        return endingTime;
    }

    public ItemAuctionExtendState getScheduledAuctionEndingExtendState() {
        WorldPartition.assertOwner();
        return scheduledAuctionEndingExtendState;
    }

    public void setScheduledAuctionEndingExtendState(ItemAuctionExtendState scheduledAuctionEndingExtendState) {
        WorldPartition.assertOwner();
        this.scheduledAuctionEndingExtendState = scheduledAuctionEndingExtendState;
    }

    public ItemAuctionExtendState getAuctionEndingExtendState() {
        WorldPartition.assertOwner();
        return auctionEndingExtendState;
    }

    public ItemInfo getItemInfo() {
        WorldPartition.assertOwner();
        return itemInfo;
    }

    public ItemAuctionBid getHighestBid() {
        WorldPartition.assertOwner();
        return highestBid;
    }

    public ItemAuctionState getAuctionState() {
        WorldPartition.assertOwner();
        return auctionState;
    }

    public boolean setAuctionState(ItemAuctionState expected, ItemAuctionState wanted) {
        WorldPartition.assertOwner();
        if (auctionState != expected) {
            return false;
        }

        auctionState = wanted;
        return true;
    }

    public void endBidding() {
        WorldPartition.assertOwner();
        auctionState = ItemAuctionState.FINISHED;
        winnerId = highestBid.getPlayerObjId();
        finishPending = true;
    }

    /** The finish transaction committed FINISHED, or an earlier attempt did. */
    public void finishCommitted() {
        WorldPartition.assertOwner();
        finishPending = false;
        ItemAuctionManager.getInstance().finishCommitted(this);
    }

    public ItemAuctionRow row() {
        WorldPartition.assertOwner();
        return ItemAuctionRow.builder()
                .auctionId(auctionId)
                .instanceId(instanceId)
                .auctionItemId(auctionItem.getAuctionItemId())
                .startingTime(instantOrNull(startingTime))
                .endingTime(instantOrNull(endingTime))
                .state(finishPending ? ItemAuctionState.STARTED : auctionState)
                .winnerId(finishPending ? null : winnerId)
                .build();
    }

    public List<BidOfAuction> bidRows() {
        WorldPartition.assertOwner();
        final List<BidOfAuction> rows = new ArrayList<>(auctionBids.size());
        for (ItemAuctionBid bid : auctionBids) {
            rows.add(BidOfAuction.builder()
                    .auctionId(auctionId)
                    .bid(ItemAuctionBidRow.builder()
                            .characterId(bid.getPlayerObjId())
                            .lastBid(bid.getLastBid())
                            .build())
                    .build());
        }
        return rows;
    }

    public boolean isWonBy(int playerObjId) {
        WorldPartition.assertOwner();
        return (winnerId != null) && (winnerId == playerObjId);
    }

    /** @return whether the character had a bid here */
    public boolean forgetBidder(int playerObjId) {
        WorldPartition.assertOwner();
        if (!auctionBids.removeIf(bid -> bid.getPlayerObjId() == playerObjId)) {
            return false;
        }
        highestBid = highest(auctionBids);
        if (isWonBy(playerObjId)) {
            winnerId = null;
        }
        return true;
    }

    public Item createNewItemInstance() {
        WorldPartition.assertOwner();
        return auctionItem.createNewItemInstance();
    }

    public long getAuctionInitBid() {
        WorldPartition.assertOwner();
        return auctionItem.getAuctionInitBid();
    }

    public long getFinishingTimeRemaining() {
        WorldPartition.assertOwner();
        return Math.max(endingTime - ClockBridge.wallMillis(), 0);
    }

    private int getAndSetLastBidPlayerObjectId(int playerObjId) {
        final int lastBid = lastBidPlayerObjId;
        lastBidPlayerObjId = playerObjId;
        return lastBid;
    }

    /** One move: the adena paid and the bid row commit together. */
    public void registerBid(Player player, long newBid) {
        WorldPartition.assertOwner();
        if (player == null) {
            throw new NullPointerException();
        }

        WorldPartition.writeBehind().move(() -> bid(player, newBid));
    }

    private void bid(Player player, long newBid) {
        if (newBid < auctionItem.getAuctionInitBid()) {
            player.tell(MessageKey.YOUR_BID_PRICE_MUST_BE_HIGHER_THAN_THE_MINIMUM_PRICE_CURRENTLY_BEING_BID);
            return;
        }

        if (newBid > 100000000000L) {
            player.tell(MessageKey.BIDDING_IS_NOT_ALLOWED_BECAUSE_THE_MAXIMUM_BIDDING_PRICE_EXCEEDS_100_BILLION);
            return;
        }

        if (auctionState != ItemAuctionState.STARTED) {
            return;
        }

        if ((highestBid != null) && (newBid < highestBid.getLastBid())) {
            player.tell(MessageKey.YOUR_BID_MUST_BE_HIGHER_THAN_THE_CURRENT_HIGHEST_BID);
            return;
        }

        final int playerObjId = player.getObjectId();
        ItemAuctionBid bid = findBid(playerObjId);
        if (bid == null) {
            if (!reduceItemCount(player, newBid)) {
                player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA_FOR_THIS_BID);
                return;
            }

            bid = new ItemAuctionBid(playerObjId, newBid);
            auctionBids.add(bid);
        } else {
            if (!bid.isCanceled()) {
                if (!reduceItemCount(player, newBid - bid.getLastBid())) {
                    player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA_FOR_THIS_BID);
                    return;
                }
            } else if (!reduceItemCount(player, newBid)) {
                player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA_FOR_THIS_BID);
                return;
            }

            bid.setLastBid(newBid);
        }

        onPlayerBid(player, bid);
        WorldPartition.writeBehind().join(persistentId);

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_HAVE_SUBMITTED_A_BID_FOR_THE_AUCTION_OF_S1);
        sm.number(newBid);
        player.tell(sm.build());
    }

    private void onPlayerBid(Player player, ItemAuctionBid bid) {
        if (highestBid == null) {
            highestBid = bid;
        } else if (highestBid.getLastBid() < bid.getLastBid()) {
            final Player old = highestBid.getPlayer();
            if (old != null) {
                old.tell(MessageKey.YOU_HAVE_BEEN_OUTBID);
            }

            highestBid = bid;
        }

        if ((endingTime - ClockBridge.wallMillis()) <= (1000 * 60 * 10)) {
            switch (auctionEndingExtendState) {
                case INITIAL: {
                    auctionEndingExtendState = ItemAuctionExtendState.EXTEND_BY_5_MIN;
                    endingTime += ENDING_TIME_EXTEND_5;
                    broadcastToAllBiddersLater(
                            MessageShown.of(MessageKey.BIDDER_EXISTS_THE_AUCTION_TIME_HAS_BEEN_EXTENDED_BY_5_MINUTES));
                    break;
                }
                case EXTEND_BY_5_MIN: {
                    if (getAndSetLastBidPlayerObjectId(player.getObjectId()) != player.getObjectId()) {
                        auctionEndingExtendState = ItemAuctionExtendState.EXTEND_BY_3_MIN;
                        endingTime += ENDING_TIME_EXTEND_3;
                        broadcastToAllBiddersLater(
                                MessageShown.of(MessageKey.BIDDER_EXISTS_AUCTION_TIME_HAS_BEEN_EXTENDED_BY_3_MINUTES));
                    }
                    break;
                }
                case EXTEND_BY_3_MIN: {
                    if ((GeneralConfig.ALT_ITEM_AUCTION_TIME_EXTENDS_ON_BID > 0)
                            && (getAndSetLastBidPlayerObjectId(player.getObjectId()) != player.getObjectId())) {
                        auctionEndingExtendState = ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_A;
                        endingTime += GeneralConfig.ALT_ITEM_AUCTION_TIME_EXTENDS_ON_BID;
                    }
                    break;
                }
                case EXTEND_BY_CONFIG_PHASE_A: {
                    if ((getAndSetLastBidPlayerObjectId(player.getObjectId()) != player.getObjectId())
                            && (scheduledAuctionEndingExtendState == ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_B)) {
                        auctionEndingExtendState = ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_B;
                        endingTime += GeneralConfig.ALT_ITEM_AUCTION_TIME_EXTENDS_ON_BID;
                    }
                    break;
                }
                case EXTEND_BY_CONFIG_PHASE_B: {
                    if ((getAndSetLastBidPlayerObjectId(player.getObjectId()) != player.getObjectId())
                            && (scheduledAuctionEndingExtendState == ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_A)) {
                        endingTime += GeneralConfig.ALT_ITEM_AUCTION_TIME_EXTENDS_ON_BID;
                        auctionEndingExtendState = ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_A;
                    }
                }
            }
        }
    }

    // Deferred, so the notice reaches the bidder after the confirmation of his own bid.
    private void broadcastToAllBiddersLater(ViewEvent event) {
        WorldPartition.loop().execute(() -> broadcastToAllBidders(event));
    }

    public void broadcastToAllBidders(ViewEvent event) {
        WorldPartition.assertOwner();
        try (Snapshot<ItemAuctionBid> walk = ScratchBuffers.snapshot(auctionBids)) {
            for (int i = walk.size(); i-- > 0; ) {
                final ItemAuctionBid bid = walk.get(i);
                if (bid != null) {
                    final Player player = bid.getPlayer();
                    if (player != null) {
                        player.tell(event);
                    }
                }
            }
        }
    }

    public boolean cancelBid(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            throw new NullPointerException();
        }

        switch (auctionState) {
            case CREATED: {
                return false;
            }
            case FINISHED: {
                if (startingTime
                        < (ClockBridge.wallMillis()
                                - TimeUnit.MILLISECONDS.convert(
                                        GeneralConfig.ALT_ITEM_AUCTION_EXPIRED_AFTER, TimeUnit.DAYS))) {
                    return false;
                }
                break;
            }
        }

        final ItemAuctionBid bid = findBid(player.getObjectId());
        if ((bid == null)
                || ((auctionState == ItemAuctionState.FINISHED)
                        && (highestBid != null)
                        && (highestBid.getPlayerObjId() == player.getObjectId()))) {
            return false;
        }

        if ((bid == highestBid) && (auctionState == ItemAuctionState.STARTED)) {
            player.tell(MessageKey.YOU_CURRENTLY_HAVE_THE_HIGHEST_BID_BUT_THE_RESERVE_HAS_NOT_BEEN_MET);
            return true;
        }

        if (bid.isCanceled()) {
            return false;
        }

        // The bid waits here until the player can take it back in full.
        if (!player.getInventory().hasRoomForAdena(bid.getLastBid())) {
            player.tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
            return true;
        }

        WorldPartition.writeBehind().move(() -> {
            increaseItemCount(player, bid.getLastBid());
            bid.cancelBid();
            // A canceled bid is kept until the auction ends.
            if (auctionState == ItemAuctionState.FINISHED) {
                auctionBids.remove(bid);
                highestBid = highest(auctionBids);
            }
            WorldPartition.writeBehind().join(persistentId);
        });

        player.tell(MessageKey.YOU_HAVE_CANCELED_YOUR_BID);
        return true;
    }

    public void clearCanceledBids() {
        WorldPartition.assertOwner();
        if (auctionState != ItemAuctionState.FINISHED) {
            throw new IllegalStateException("Attempt to clear canceled bids for non-finished auction");
        }

        auctionBids.removeIf(ItemAuctionBid::isCanceled);
    }

    private boolean reduceItemCount(Player player, long count) {
        final List<ItemHolder> price = List.of(new ItemHolder(Inventory.ADENA_ID, count));
        if (Items.chargeAll(ItemProcessType.FEE, player, price, player)) {
            return true;
        }

        player.tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA_FOR_THIS_BID);
        return false;
    }

    private void increaseItemCount(Player player, long count) {
        Items.grant(ItemProcessType.REFUND, player, Inventory.ADENA_ID, count, player);
    }

    /** The last bid of the player, or -1 if none. */
    public long getLastBid(Player player) {
        WorldPartition.assertOwner();
        final ItemAuctionBid bid = findBid(player.getObjectId());
        return bid != null ? bid.getLastBid() : -1L;
    }

    public ItemAuctionBid getBidFor(int playerObjId) {
        WorldPartition.assertOwner();
        return findBid(playerObjId);
    }

    private ItemAuctionBid findBid(int playerObjId) {
        for (int i = auctionBids.size(); i-- > 0; ) {
            final ItemAuctionBid bid = auctionBids.get(i);
            if ((bid != null) && (bid.getPlayerObjId() == playerObjId)) {
                return bid;
            }
        }

        return null;
    }
}
