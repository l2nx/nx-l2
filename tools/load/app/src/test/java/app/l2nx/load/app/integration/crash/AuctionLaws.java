/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.Builder;

/**
 * An auction of an item takes the adena of a bid and keeps it until the bidder has it back; the bid of the winner stays
 * with the auction. So what the bidders have and what they have bid make one sum after every commit. The item is there
 * once its auction has ended, one piece, with the winner.
 */
final class AuctionLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";
    private static final String AUCTIONS = "game.item_auctions";
    private static final String BIDS = "game.item_auction_bids";

    private final Set<String> names;
    /** The template of the item each auctioneer sells. */
    private final Map<Integer, Integer> prizes;

    private final Set<String> bidders = new HashSet<>();
    private final Map<String, Piece> items = new HashMap<>();
    private final Map<String, Long> bids = new HashMap<>();
    private final Map<String, Auction> auctions = new HashMap<>();
    private Long begun;
    private String violation;

    AuctionLaws(Set<String> names, Map<Integer, Integer> prizes) {
        this.names = Set.copyOf(names);
        this.prizes = Map.copyOf(prizes);
    }

    /** @return the commit without what the bidders hold, for the laws of all others */
    Commit accept(Commit commit) {
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (commit.marks().contains(StreamMark.BIDDERS_STORED)) {
            begun = sum();
        }
        if (begun != null && violation == null) {
            final List<String> broken = broken();
            if (!broken.isEmpty()) {
                violation = "Commit %d (transaction %d): %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                String.join("; ", broken),
                                String.join(
                                        "\n",
                                        commit.changes().stream()
                                                .map(RowChange::toString)
                                                .toList()));
            }
        }
        return commit.toBuilder().changes(ofOthers).build();
    }

    boolean hasBegun() {
        return begun != null;
    }

    /** Auctions that have ended with a winner. */
    long ended() {
        return auctions.values().stream()
                .filter(auction -> auction.winner() != null)
                .count();
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private List<String> broken() {
        final List<String> broken = new ArrayList<>();
        final long sum = sum();
        if (sum != begun) {
            broken.add("the bidders have %d adena with their bids, not %d".formatted(sum, begun));
        }
        prizes.forEach((auctioneer, template) -> {
            final List<String> winners = auctions.values().stream()
                    .filter(auction -> auction.auctioneer() == auctioneer && auction.winner() != null)
                    .map(Auction::winner)
                    .sorted()
                    .toList();
            final List<String> holders = items.values().stream()
                    .filter(piece -> piece.templateId() == template)
                    .map(Piece::owner)
                    .sorted()
                    .toList();
            if (!holders.equals(winners)) {
                broken.add("the item %d is with %s, and its auctions were won by %s"
                        .formatted(template, holders, winners));
            }
        });
        return broken;
    }

    private long sum() {
        return items.values().stream()
                        .filter(piece -> piece.templateId() == SeededItems.ADENA)
                        .mapToLong(Piece::count)
                        .sum()
                + bids.values().stream().mapToLong(Long::longValue).sum();
    }

    /** @return whether it is about an item of theirs */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && names.contains(row.get("name"))) {
                    bidders.add(row.get("id"));
                }
            }
            case AUCTIONS -> {
                if (gone) {
                    auctions.remove(row.get("id"));
                } else {
                    auctions.put(
                            row.get("id"),
                            new Auction(Integer.parseInt(row.get("npc_id")), row.get("winner_character_id")));
                }
            }
            case BIDS -> {
                final String bid = row.get("item_auction_id") + " " + row.get("character_id");
                final String amount = gone ? null : row.get("bid_amount");
                if (amount == null) {
                    bids.remove(bid);
                } else {
                    bids.put(bid, Long.parseLong(amount));
                }
            }
            case ITEMS -> {
                final boolean theirs = items.remove(row.get("id")) != null;
                if (!gone && bidders.contains(row.get("owner_id"))) {
                    items.put(
                            row.get("id"),
                            Piece.builder()
                                    .templateId(Integer.parseInt(row.get("item_template_id")))
                                    .count(Long.parseLong(row.get("count")))
                                    .owner(row.get("owner_id"))
                                    .build());
                    return true;
                }
                return theirs;
            }
            default -> {}
        }
        return false;
    }

    private record Auction(int auctioneer, String winner) {}

    @Builder
    private record Piece(int templateId, long count, String owner) {}
}
