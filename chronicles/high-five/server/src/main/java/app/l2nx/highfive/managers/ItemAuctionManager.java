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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.item.auction.ItemAuction;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.UpsertPartWriter;
import app.l2nx.highfive.repository.auction.ItemAuctionRepository;
import app.l2nx.highfive.repository.auction.model.BidOfAuction;
import app.l2nx.highfive.repository.auction.model.ItemAuctionBidRow;
import app.l2nx.highfive.repository.auction.model.ItemAuctionRow;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.File;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author Forsaiken
 */
@Slf4j
@Component
@SingleWriter
public class ItemAuctionManager implements CharacterRowHolder {
    private static ItemAuctionManager instance;

    private Int2ObjectMap<ItemAuctionInstance> managerInstances = Int2ObjectMaps.emptyMap();

    /** The auctions memory holds, by auctioneer; each auctioneer's rows are one aggregate. */
    private final Int2ObjectMap<HeldAuctions> held = new Int2ObjectOpenHashMap<>();

    private final ItemAuctionRepository itemAuctionRepository;
    private final BackgroundQueries queries;

    public ItemAuctionManager(ItemAuctionRepository itemAuctionRepository, BackgroundQueries queries) {
        this.itemAuctionRepository = itemAuctionRepository;
        this.queries = queries;
        instance = this;
    }

    public void load() {
        WorldPartition.assertOwner();
        if (!GeneralConfig.ALT_ITEM_AUCTION_ENABLED) {
            log.info("Disabled.");
            return;
        }

        final File file = new File(ServerConfig.DATAPACK_ROOT, "data/ItemAuctions.xml");
        if (!file.exists()) {
            log.warn("Missing ItemAuctions.xml!");
            return;
        }

        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setValidating(false);
        factory.setIgnoringComments(true);

        final Int2ObjectMap<ItemAuctionInstance> loading = new Int2ObjectLinkedOpenHashMap<>();
        try {
            final Document document = factory.newDocumentBuilder().parse(file);
            for (Node na = document.getFirstChild(); na != null; na = na.getNextSibling()) {
                if ("list".equalsIgnoreCase(na.getNodeName())) {
                    for (Node nb = na.getFirstChild(); nb != null; nb = nb.getNextSibling()) {
                        if ("instance".equalsIgnoreCase(nb.getNodeName())) {
                            final NamedNodeMap nab = nb.getAttributes();
                            final int instanceId =
                                    Integer.parseInt(nab.getNamedItem("id").getNodeValue());

                            if (loading.containsKey(instanceId)) {
                                throw new Exception("Dublicated instanceId " + instanceId);
                            }

                            loading.put(instanceId, new ItemAuctionInstance(instanceId, nb));
                        }
                    }
                }
            }

            log.info("Loaded {} instance(s).", loading.size());
        } catch (Exception e) {
            log.error("Failed loading auctions from xml.", e);
        }

        managerInstances = Int2ObjectMaps.unmodifiable(loading);
    }

    public void shutdown() {
        WorldPartition.assertOwner();
        for (ItemAuctionInstance instance : managerInstances.values()) {
            instance.shutdown();
        }
    }

    public ItemAuctionInstance getManagerInstance(int instanceId) {
        WorldPartition.assertOwner();
        return managerInstances.get(instanceId);
    }

    /**
     * Startup pass: the stored auctions of the auctioneer, in creation order, with their bids. They are the saved-rows of
     * its aggregate, so a row the auctioneer does not take back into memory is deleted by the next save.
     */
    @StartupPass
    public Map<ItemAuctionRow, List<ItemAuctionBidRow>> loadAuctions(int instanceId) {
        WorldPartition.assertOwner();
        final List<ItemAuctionRow> auctions = itemAuctionRepository.findByInstance(instanceId);
        final List<BidOfAuction> bids = itemAuctionRepository.findBidsByInstance(instanceId);
        held(instanceId).stored(auctions, bids);
        final Map<Integer, List<ItemAuctionBidRow>> bidsByAuction = bids.stream()
                .collect(Collectors.groupingBy(
                        BidOfAuction::auctionId, Collectors.mapping(BidOfAuction::bid, Collectors.toList())));
        final Map<ItemAuctionRow, List<ItemAuctionBidRow>> loaded = new LinkedHashMap<>();
        auctions.forEach(auction -> loaded.put(auction, bidsByAuction.getOrDefault(auction.auctionId(), List.of())));
        return loaded;
    }

    /**
     * Inserts a new auction off the loop, its id comes from the database, and tries again until it commits: the same
     * auction created again answers the stored id.
     *
     * @param created on the world loop, with the id of the stored row
     */
    public void create(ItemAuctionRow auction, IntConsumer created) {
        WorldPartition.assertOwner();
        queries.runUntilCommitted(
                "Auction of instance " + auction.instanceId() + " starting " + auction.startingTime(),
                () -> itemAuctionRepository.create(auction),
                WorldPartition::offer,
                created::accept);
    }

    /** An auction object is a stored one: loaded, or created by {@link #create}. Its rows are saved-rows as they are. */
    public void hold(ItemAuction auction) {
        WorldPartition.assertOwner();
        final HeldAuctions auctions = held(auction.getInstanceId());
        auctions.auctions.put(auction.getAuctionId(), auction);
        auctions.stored(List.of(auction.row()), auction.bidRows());
    }

    /** The finish transaction committed the auction's FINISHED state: no save writes it again. */
    public void finishCommitted(ItemAuction auction) {
        WorldPartition.assertOwner();
        held(auction.getInstanceId())
                .auctionPart
                .committedElsewhere(Map.of(auction.getAuctionId(), auction.row()), List.of());
    }

    /** @return the auctions of the auctioneer in load and creation order */
    public Collection<ItemAuction> auctionsOf(int instanceId) {
        WorldPartition.assertOwner();
        final HeldAuctions auctions = held.get(instanceId);
        return auctions == null ? List.of() : List.copyOf(auctions.auctions.values());
    }

    public List<ItemAuctionRow> auctionRows(int instanceId) {
        WorldPartition.assertOwner();
        return held(instanceId).auctionRows();
    }

    public List<BidOfAuction> bidRows(int instanceId) {
        WorldPartition.assertOwner();
        return held(instanceId).bidRows();
    }

    /** The deletion cascaded to the character's bids: memory drops them and the aggregate takes them as deleted. */
    @Override
    public void forgetCharacter(int handle, UUID characterId) {
        WorldPartition.assertOwner();
        for (HeldAuctions auctions : held.values()) {
            for (ItemAuction auction : auctions.auctions.values()) {
                final boolean won = auction.isWonBy(handle);
                if (auction.forgetBidder(handle)) {
                    if (won) {
                        // The key of the deleted winner is gone from the row as well.
                        auctions.auctionPart.committedElsewhere(
                                Map.of(auction.getAuctionId(), auction.row()), List.of());
                    }
                    auctions.bidPart.committedElsewhere(
                            Map.of(),
                            List.of(BidOfAuction.Key.builder()
                                    .auctionId(auction.getAuctionId())
                                    .characterId(handle)
                                    .build()));
                }
            }
        }
    }

    private HeldAuctions held(int instanceId) {
        return held.computeIfAbsent(instanceId, HeldAuctions::new);
    }

    private final class HeldAuctions {
        // Load and creation order, which picks the current auction among equal starting times on every run.
        private final Int2ObjectLinkedOpenHashMap<ItemAuction> auctions = new Int2ObjectLinkedOpenHashMap<>();
        private final AggregatePart<Integer, ItemAuctionRow> auctionPart;
        private final AggregatePart<BidOfAuction.Key, BidOfAuction> bidPart;

        private HeldAuctions(int instanceId) {
            auctionPart = AggregatePart.keyed(
                    "item_auctions",
                    List.of(),
                    this::auctionRows,
                    ItemAuctionRow::auctionId,
                    UpsertPartWriter.<ItemAuctionRow>builder()
                            .upsert(itemAuctionRepository::save)
                            .delete(row -> itemAuctionRepository.delete(row.auctionId()))
                            .build(),
                    () -> itemAuctionRepository.findByInstance(instanceId));
            bidPart = AggregatePart.keyed(
                    "item_auction_bids",
                    List.of(),
                    this::bidRows,
                    BidOfAuction::key,
                    UpsertPartWriter.<BidOfAuction>builder()
                            .upsert(row -> itemAuctionRepository.saveBid(row.auctionId(), row.bid()))
                            .delete(row -> itemAuctionRepository.deleteBid(
                                    row.auctionId(), row.bid().characterId()))
                            .build(),
                    () -> itemAuctionRepository.findBidsByInstance(instanceId));
            WorldPartition.writeBehind()
                    .register(new ItemAuctionAggregate(
                            AggregateIds.named(ItemAuctionAggregate.TYPE, instanceId), List.of(auctionPart, bidPart)));
        }

        private void stored(Collection<ItemAuctionRow> rows, Collection<BidOfAuction> bids) {
            auctionPart.committedElsewhere(index(rows, ItemAuctionRow::auctionId), List.of());
            bidPart.committedElsewhere(index(bids, BidOfAuction::key), List.of());
        }

        private List<ItemAuctionRow> auctionRows() {
            return auctions.values().stream().map(ItemAuction::row).toList();
        }

        private List<BidOfAuction> bidRows() {
            return auctions.values().stream()
                    .flatMap(auction -> auction.bidRows().stream())
                    .toList();
        }
    }

    private static <K, R> Map<K, R> index(Collection<R> rows, Function<R, K> key) {
        return rows.stream().collect(Collectors.toMap(key, Function.identity()));
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static ItemAuctionManager getInstance() {
        WorldPartition.assertOwner();
        final ItemAuctionManager current = instance;
        if (current == null) {
            throw new IllegalStateException("ItemAuctionManager is used before the Spring context created it.");
        }
        return current;
    }
}
