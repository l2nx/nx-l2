/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.entity.item.auction;

import static app.l2nx.highfive.repository.LegacyValues.epochMillisOrZero;
import static app.l2nx.highfive.repository.LegacyValues.instantOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.itemauction.WorldItemAuctions;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.model.ItemAuctionBidRow;
import app.l2nx.highfive.repository.auction.model.ItemAuctionRow;
import app.l2nx.highfive.util.StatSet;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

@Slf4j
@SingleWriter
public class ItemAuctionInstance {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss dd.MM.yy");

    private static final long START_TIME_SPACE = TimeUnit.MILLISECONDS.convert(1, TimeUnit.MINUTES);
    private static final long FINISH_TIME_SPACE = TimeUnit.MILLISECONDS.convert(10, TimeUnit.MINUTES);

    private final int instanceId;
    private final List<AuctionItem> items = new ArrayList<>();
    private final AuctionDateGenerator dateGenerator;

    private ItemAuction currentAuction;

    private ItemAuction nextAuction;

    private ScheduledFuture<?> stateTask;

    private boolean creating;

    public ItemAuctionInstance(int instanceId, Node node) throws Exception {
        this.instanceId = instanceId;

        final NamedNodeMap nanode = node.getAttributes();
        final StatSet generatorConfig = new StatSet();
        for (int i = nanode.getLength(); i-- > 0; ) {
            final Node n = nanode.item(i);
            if (n != null) {
                generatorConfig.set(n.getNodeName(), n.getNodeValue());
            }
        }

        dateGenerator = new AuctionDateGenerator(generatorConfig);

        for (Node na = node.getFirstChild(); na != null; na = na.getNextSibling()) {
            try {
                if ("item".equalsIgnoreCase(na.getNodeName())) {
                    final NamedNodeMap naa = na.getAttributes();
                    final int auctionLength =
                            Integer.parseInt(naa.getNamedItem("auctionLength").getNodeValue());
                    final int itemId =
                            Integer.parseInt(naa.getNamedItem("itemId").getNodeValue());
                    if (auctionLength < 1) {
                        throw new IllegalArgumentException(
                                "auctionLength < 1 for instanceId: " + this.instanceId + ", itemId " + itemId);
                    }

                    final int auctionItemId =
                            Integer.parseInt(naa.getNamedItem("auctionItemId").getNodeValue());
                    final long auctionInitBid =
                            Integer.parseInt(naa.getNamedItem("auctionInitBid").getNodeValue());
                    final int itemCount =
                            Integer.parseInt(naa.getNamedItem("itemCount").getNodeValue());
                    final StatSet itemExtra = new StatSet();
                    final AuctionItem item =
                            new AuctionItem(auctionItemId, auctionLength, auctionInitBid, itemId, itemCount, itemExtra);

                    if (!item.checkItemExists()) {
                        throw new IllegalArgumentException("Item with id " + itemId + " not found");
                    }

                    for (AuctionItem tmp : items) {
                        if (tmp.getAuctionItemId() == auctionItemId) {
                            throw new IllegalArgumentException("Dublicated auction item id " + auctionItemId);
                        }
                    }

                    items.add(item);

                    for (Node nb = na.getFirstChild(); nb != null; nb = nb.getNextSibling()) {
                        if ("extra".equalsIgnoreCase(nb.getNodeName())) {
                            final NamedNodeMap nab = nb.getAttributes();
                            for (int i = nab.getLength(); i-- > 0; ) {
                                final Node n = nab.item(i);
                                if (n != null) {
                                    itemExtra.set(n.getNodeName(), n.getNodeValue());
                                }
                            }
                        }
                    }
                }
            } catch (IllegalArgumentException e) {
                log.warn("Failed loading auction item", e);
            }
        }

        if (items.isEmpty()) {
            throw new IllegalArgumentException("No items defined");
        }

        final ItemAuctionManager manager = ItemAuctionManager.getInstance();
        for (Map.Entry<ItemAuctionRow, List<ItemAuctionBidRow>> stored :
                manager.loadAuctions(this.instanceId).entrySet()) {
            loadAuction(stored.getKey(), stored.getValue());
        }

        log.info(
                "Loaded {} item(s) and registered {} auction(s) for instance {}.",
                items.size(),
                manager.auctionsOf(this.instanceId).size(),
                this.instanceId);
        checkAndSetCurrentAndNextAuction();
    }

    public ItemAuction getCurrentAuction() {
        WorldPartition.assertOwner();
        return currentAuction;
    }

    public ItemAuction getNextAuction() {
        WorldPartition.assertOwner();
        return nextAuction;
    }

    public void shutdown() {
        WorldPartition.assertOwner();
        if (stateTask != null) {
            stateTask.cancel(false);
        }
    }

    private AuctionItem getAuctionItem(int auctionItemId) {
        for (int i = items.size(); i-- > 0; ) {
            final AuctionItem item = items.get(i);
            if (item.getAuctionItemId() == auctionItemId) {
                return item;
            }
        }

        return null;
    }

    protected void checkAndSetCurrentAndNextAuction() {
        final ItemAuction[] auctions =
                ItemAuctionManager.getInstance().auctionsOf(instanceId).toArray(new ItemAuction[0]);

        ItemAuction currentAuction = null;
        ItemAuction nextAuction = null;

        switch (auctions.length) {
            case 0: {
                createAuction(ClockBridge.wallMillis() + START_TIME_SPACE);
                break;
            }
            case 1: {
                switch (auctions[0].getAuctionState()) {
                    case CREATED: {
                        if (auctions[0].getStartingTime() < (ClockBridge.wallMillis() + START_TIME_SPACE)) {
                            currentAuction = auctions[0];
                            createAuction(ClockBridge.wallMillis() + START_TIME_SPACE);
                        } else {
                            nextAuction = auctions[0];
                        }
                        break;
                    }
                    case STARTED: {
                        currentAuction = auctions[0];
                        createAuction(Math.max(
                                currentAuction.getEndingTime() + FINISH_TIME_SPACE,
                                ClockBridge.wallMillis() + START_TIME_SPACE));
                        break;
                    }
                    case FINISHED: {
                        currentAuction = auctions[0];
                        createAuction(ClockBridge.wallMillis() + START_TIME_SPACE);
                        break;
                    }
                    default: {
                        throw new IllegalArgumentException();
                    }
                }
                break;
            }
            default: {
                Arrays.sort(
                        auctions,
                        Comparator.comparingLong(ItemAuction::getStartingTime).reversed());

                // Just to make sure we won't skip any auction because of little different times.
                final long currentTime = ClockBridge.wallMillis();

                for (ItemAuction auction : auctions) {
                    if ((auction.getAuctionState() == ItemAuctionState.STARTED)
                            || (auction.getStartingTime() <= currentTime)) {
                        currentAuction = auction;
                        break;
                    }
                }

                for (ItemAuction auction : auctions) {
                    if ((auction.getStartingTime() > currentTime) && (currentAuction != auction)) {
                        nextAuction = auction;
                        break;
                    }
                }

                if (nextAuction == null) {
                    createAuction(ClockBridge.wallMillis() + START_TIME_SPACE);
                }
                break;
            }
        }

        this.currentAuction = currentAuction;
        this.nextAuction = nextAuction;
        scheduleState();
    }

    private void scheduleState() {
        if ((currentAuction != null) && (currentAuction.getAuctionState() != ItemAuctionState.FINISHED)) {
            if (currentAuction.getAuctionState() == ItemAuctionState.STARTED) {
                setStateTask(WorldPartition.loop()
                        .schedule(
                                new ScheduleAuctionTask(currentAuction),
                                Math.max(currentAuction.getEndingTime() - ClockBridge.wallMillis(), 0),
                                TimeUnit.MILLISECONDS));
            } else {
                setStateTask(WorldPartition.loop()
                        .schedule(
                                new ScheduleAuctionTask(currentAuction),
                                Math.max(currentAuction.getStartingTime() - ClockBridge.wallMillis(), 0),
                                TimeUnit.MILLISECONDS));
            }

            log.info("Schedule current auction {} for instance {}", currentAuction.getAuctionId(), instanceId);
        } else if (nextAuction != null) {
            setStateTask(WorldPartition.loop()
                    .schedule(
                            new ScheduleAuctionTask(nextAuction),
                            Math.max(nextAuction.getStartingTime() - ClockBridge.wallMillis(), 0),
                            TimeUnit.MILLISECONDS));
            log.info(
                    "Schedule next auction {} on {} for instance {}",
                    nextAuction.getAuctionId(),
                    DATE_FORMAT.format(Instant.ofEpochMilli(nextAuction.getStartingTime())
                            .atZone(ClockBridge.wallClock().getZone())),
                    instanceId);
        }
    }

    public ItemAuction getAuction(int auctionId) {
        WorldPartition.assertOwner();
        for (ItemAuction auction : ItemAuctionManager.getInstance().auctionsOf(instanceId)) {
            if (auction.getAuctionId() == auctionId) {
                return auction;
            }
        }
        return null;
    }

    /**
     * @return the started and finished auctions the player bid on, in load and creation order
     */
    public List<ItemAuction> getAuctionsByBidder(int bidderObjId) {
        WorldPartition.assertOwner();
        final List<ItemAuction> stack = new ArrayList<>();
        for (ItemAuction auction : ItemAuctionManager.getInstance().auctionsOf(instanceId)) {
            if ((auction.getAuctionState() != ItemAuctionState.CREATED) && (auction.getBidFor(bidderObjId) != null)) {
                stack.add(auction);
            }
        }

        return stack;
    }

    private class ScheduleAuctionTask implements Runnable {
        private final ItemAuction auction;

        public ScheduleAuctionTask(ItemAuction auction) {
            this.auction = auction;
        }

        @Override
        public void run() {
            try {
                runImpl();
            } catch (Exception e) {
                log.error("Failed scheduling auction {}", auction.getAuctionId(), e);
            }
        }

        private void runImpl() throws Exception {
            final ItemAuctionState state = auction.getAuctionState();
            switch (state) {
                case CREATED: {
                    if (!auction.setAuctionState(state, ItemAuctionState.STARTED)) {
                        throw new IllegalStateException(
                                "Could not set auction state: " + ItemAuctionState.STARTED + ", expected: " + state);
                    }

                    log.info("Auction {} has started for instance {}", auction.getAuctionId(), auction.getInstanceId());
                    checkAndSetCurrentAndNextAuction();
                    break;
                }
                case STARTED: {
                    switch (auction.getAuctionEndingExtendState()) {
                        case EXTEND_BY_5_MIN: {
                            if (auction.getScheduledAuctionEndingExtendState() == ItemAuctionExtendState.INITIAL) {
                                auction.setScheduledAuctionEndingExtendState(ItemAuctionExtendState.EXTEND_BY_5_MIN);
                                setStateTask(WorldPartition.loop()
                                        .schedule(
                                                this,
                                                Math.max(auction.getEndingTime() - ClockBridge.wallMillis(), 0),
                                                TimeUnit.MILLISECONDS));
                                return;
                            }
                            break;
                        }
                        case EXTEND_BY_3_MIN: {
                            if (auction.getScheduledAuctionEndingExtendState()
                                    != ItemAuctionExtendState.EXTEND_BY_3_MIN) {
                                auction.setScheduledAuctionEndingExtendState(ItemAuctionExtendState.EXTEND_BY_3_MIN);
                                setStateTask(WorldPartition.loop()
                                        .schedule(
                                                this,
                                                Math.max(auction.getEndingTime() - ClockBridge.wallMillis(), 0),
                                                TimeUnit.MILLISECONDS));
                                return;
                            }
                            break;
                        }
                        case EXTEND_BY_CONFIG_PHASE_A: {
                            if (auction.getScheduledAuctionEndingExtendState()
                                    != ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_B) {
                                auction.setScheduledAuctionEndingExtendState(
                                        ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_B);
                                setStateTask(WorldPartition.loop()
                                        .schedule(
                                                this,
                                                Math.max(auction.getEndingTime() - ClockBridge.wallMillis(), 0),
                                                TimeUnit.MILLISECONDS));
                                return;
                            }
                            break;
                        }
                        case EXTEND_BY_CONFIG_PHASE_B: {
                            if (auction.getScheduledAuctionEndingExtendState()
                                    != ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_A) {
                                auction.setScheduledAuctionEndingExtendState(
                                        ItemAuctionExtendState.EXTEND_BY_CONFIG_PHASE_A);
                                setStateTask(WorldPartition.loop()
                                        .schedule(
                                                this,
                                                Math.max(auction.getEndingTime() - ClockBridge.wallMillis(), 0),
                                                TimeUnit.MILLISECONDS));
                                return;
                            }
                        }
                    }

                    final ItemAuctionBid winner = auction.getHighestBid();
                    if (winner != null) {
                        auction.endBidding();
                        WorldItemAuctions.getInstance()
                                .finish(
                                        auction.getAuctionId(),
                                        winner.getPlayerObjId(),
                                        auction::createNewItemInstance,
                                        () -> {
                                            auction.finishCommitted();
                                            onAuctionFinished(auction);
                                            checkAndSetCurrentAndNextAuction();
                                        });
                        break;
                    }
                    if (!auction.setAuctionState(state, ItemAuctionState.FINISHED)) {
                        throw new IllegalStateException(
                                "Could not set auction state: " + ItemAuctionState.FINISHED + ", expected: " + state);
                    }

                    onAuctionFinished(auction);
                    checkAndSetCurrentAndNextAuction();
                    break;
                }
                default: {
                    throw new IllegalStateException("Invalid state: " + state);
                }
            }
        }
    }

    protected void onAuctionFinished(ItemAuction auction) {
        auction.broadcastToAllBidders(
                new SystemMessage(SystemMessageId.S1_S_AUCTION_HAS_ENDED).addInt(auction.getAuctionId()));

        final ItemAuctionBid bid = auction.getHighestBid();
        if (bid == null) {
            log.info(
                    "Auction {} has finished. There have not been any bid for instance {}",
                    auction.getAuctionId(),
                    instanceId);
            return;
        }
        final Player player = bid.getPlayer();
        if (player != null) {
            player.sendPacket(
                    SystemMessageId
                            .YOU_HAVE_BID_THE_HIGHEST_PRICE_AND_HAVE_WON_THE_ITEM_THE_ITEM_CAN_BE_FOUND_IN_YOUR_PERSONAL_WAREHOUSE);
        }
        log.info(
                "Auction {} has finished. Highest bid by {} for instance {}",
                auction.getAuctionId(),
                CharInfoTable.getInstance().getNameById(bid.getPlayerObjId()),
                instanceId);
        auction.clearCanceledBids();
    }

    protected void setStateTask(ScheduledFuture<?> future) {
        final ScheduledFuture<?> stateTask = this.stateTask;
        if (stateTask != null) {
            stateTask.cancel(false);
        }

        this.stateTask = future;
    }

    /**
     * Stores a new next auction; its id comes from the database, so it becomes the next auction once its row is stored,
     * and the check runs again a minute after a failed insert.
     */
    private void createAuction(long after) {
        if (creating) {
            return;
        }
        creating = true;
        final AuctionItem auctionItem = items.get(ClockBridge.random().nextInt(items.size()));
        final long startingTime = dateGenerator.nextDate(after);
        final long endingTime =
                startingTime + TimeUnit.MILLISECONDS.convert(auctionItem.getAuctionLength(), TimeUnit.MINUTES);
        ItemAuctionManager.getInstance()
                .create(
                        ItemAuctionRow.builder()
                                .instanceId(instanceId)
                                .auctionItemId(auctionItem.getAuctionItemId())
                                .startingTime(instantOrNull(startingTime))
                                .endingTime(instantOrNull(endingTime))
                                .state(ItemAuctionState.CREATED)
                                .build(),
                        auctionId -> {
                            creating = false;
                            nextAuction = new ItemAuction(auctionId, instanceId, startingTime, endingTime, auctionItem);
                            scheduleState();
                        },
                        () -> {
                            creating = false;
                            WorldPartition.loop()
                                    .schedule(
                                            this::checkAndSetCurrentAndNextAuction,
                                            START_TIME_SPACE,
                                            TimeUnit.MILLISECONDS);
                        });
    }

    /** An auction it does not load stays out of memory, so the next save deletes its stored rows. */
    private void loadAuction(ItemAuctionRow row, List<ItemAuctionBidRow> bids) {
        final int auctionId = row.auctionId();
        final long startingTime = epochMillisOrZero(row.startingTime());
        final long endingTime = epochMillisOrZero(row.endingTime());
        if (startingTime >= endingTime) {
            log.warn("Invalid starting/ending paramaters for auction: {}", auctionId);
            return;
        }

        final AuctionItem auctionItem = getAuctionItem(row.auctionItemId());
        if (auctionItem == null) {
            log.warn("AuctionItem: {}, not found for auction: {}", row.auctionItemId(), auctionId);
            return;
        }

        final ItemAuctionState auctionState = row.state();
        if ((auctionState == ItemAuctionState.FINISHED)
                && (startingTime
                        < (ClockBridge.wallMillis()
                                - TimeUnit.MILLISECONDS.convert(
                                        GeneralConfig.ALT_ITEM_AUCTION_EXPIRED_AFTER, TimeUnit.DAYS)))) {
            log.info("Clearing expired auction: {}", auctionId);
            return;
        }

        final List<ItemAuctionBid> auctionBids = new ArrayList<>();
        for (ItemAuctionBidRow bid : bids) {
            auctionBids.add(new ItemAuctionBid(bid.characterId(), bid.lastBid()));
        }

        // The new auction holds itself in the manager.
        new ItemAuction(auctionId, instanceId, startingTime, endingTime, auctionItem, auctionBids, auctionState);
    }
}
