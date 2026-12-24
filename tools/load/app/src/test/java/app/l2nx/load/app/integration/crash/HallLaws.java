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
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Clans bid for halls with the adena of their warehouses, and sell their own. In each commit the warehouses change by exactly
 * what the bids and the sales in it explain: a bid is taken whole; a bid that goes comes back but for a tenth; that of a
 * winner goes to the seller, but for a tenth, with the deposit the seller has paid; the server keeps it for a hall of its
 * own. A hall gets a new owner only for the highest bid, and a lease is taken once.
 */
final class HallLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String ITEMS = "game.items";
    private static final String SALES = "game.clan_hall_auctions";
    private static final String BIDS = "game.clan_hall_auction_bids";
    private static final String HALLS = "game.clan_hall_states";

    private final Set<String> names;
    private final Set<Integer> halls;
    /** Also the deposit of a sale. */
    private final long lease;

    private final Set<String> leaders = new HashSet<>();
    private final Set<String> clans = new HashSet<>();
    private final Map<String, Long> adena = new HashMap<>();
    /** By hall and clan. */
    private final Map<Integer, Map<String, Long>> bids = new HashMap<>();

    /** Who sells a hall, by hall; nobody for one of the server. */
    private final Map<Integer, Optional<String>> sellers = new HashMap<>();

    private final Map<Integer, Owned> owned = new HashMap<>();
    private int sold;
    private boolean begun;
    private String violation;

    HallLaws(Set<String> names, Set<Integer> halls, long lease) {
        this.names = Set.copyOf(names);
        this.halls = Set.copyOf(halls);
        this.lease = lease;
    }

    /** What a clan gets back of a bid. */
    static long returned(long bid) {
        return (long) (bid * 0.9);
    }

    /** @return the commit without what the clans hold, for the laws of all others */
    Commit accept(Commit commit) {
        final long adenaBefore = sum(adena);
        final Map<Integer, Map<String, Long>> bidsBefore = new HashMap<>();
        bids.forEach((hall, ofHall) -> bidsBefore.put(hall, Map.copyOf(ofHall)));
        final Map<Integer, Optional<String>> sellersBefore = Map.copyOf(sellers);
        final Map<Integer, Owned> ownedBefore = Map.copyOf(owned);
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final List<String> broken = new ArrayList<>();
            long explained = 0;
            for (int hall : halls) {
                final Sale before = new Sale(
                        bidsBefore.getOrDefault(hall, Map.of()),
                        sellersBefore.get(hall),
                        ownedBefore.getOrDefault(hall, Owned.BY_NOBODY));
                final Sale after = new Sale(
                        bids.getOrDefault(hall, Map.of()),
                        sellers.get(hall),
                        owned.getOrDefault(hall, Owned.BY_NOBODY));
                explained += explained(before, after);
                final String winner = after.owned().clan();
                if (winner != null && !winner.equals(before.owned().clan())) {
                    sold++;
                    final long highest = before.bids().values().stream()
                            .mapToLong(Long::longValue)
                            .max()
                            .orElse(0);
                    if (before.bids().getOrDefault(winner, 0L) != highest || highest == 0 || !after.isOver()) {
                        broken.add(
                                "the hall %d goes to %s: %s before, %s after".formatted(hall, winner, before, after));
                    }
                }
            }
            final long changed = sum(adena) - adenaBefore;
            if (changed != explained) {
                broken.add("the warehouses have %d adena more, and the sales explain %d".formatted(changed, explained));
            }
            if (!broken.isEmpty()) {
                violation = "Commit %d (transaction %d): %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                String.join("; ", broken),
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        begun |= commit.marks().contains(StreamMark.HALL_BIDDERS_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    private long explained(Sale before, Sale after) {
        final String winner = after.owned().clan();
        final boolean isSold = winner != null && !winner.equals(before.owned().clan());
        long explained = 0;
        for (String clan : clans) {
            final long bidBefore = before.bids().getOrDefault(clan, 0L);
            final long bidAfter = after.bids().getOrDefault(clan, 0L);
            if (bidAfter > 0) {
                explained += bidBefore - bidAfter;
            } else if (!isSold || !clan.equals(winner)) {
                explained += returned(bidBefore);
            } else if (before.isOfAClan()) {
                explained += returned(bidBefore) + lease;
            }
        }
        if (after.isOfAClan() && before.isOver()) {
            explained -= lease;
        }
        if (!isSold && after.owned().paidUntil().compareTo(before.owned().paidUntil()) > 0) {
            explained -= lease;
        }
        return explained;
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many halls have a new owner. */
    int sold() {
        return sold;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private static long sum(Map<String, Long> counts) {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    /** @return whether it is about an item of theirs */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && names.contains(row.get("name"))) {
                    leaders.add(row.get("id"));
                }
            }
            case CLANS -> {
                if (!gone && leaders.contains(row.get("leader_character_id"))) {
                    clans.add(row.get("id"));
                }
            }
            case SALES -> {
                final int hall = Integer.parseInt(row.get("clan_hall_id"));
                if (gone) {
                    sellers.remove(hall);
                } else {
                    sellers.put(hall, Optional.ofNullable(row.get("seller_clan_id")));
                }
            }
            case BIDS -> {
                final Map<String, Long> ofHall =
                        bids.computeIfAbsent(Integer.parseInt(row.get("clan_hall_id")), _ -> new HashMap<>());
                if (gone) {
                    ofHall.remove(row.get("clan_id"));
                } else {
                    ofHall.put(row.get("clan_id"), Long.parseLong(row.get("bid_amount")));
                }
            }
            case HALLS -> {
                final int hall = Integer.parseInt(row.get("clan_hall_id"));
                if (gone) {
                    owned.remove(hall);
                } else {
                    owned.put(hall, new Owned(row.get("owner_clan_id"), Objects.toString(row.get("paid_until"), "")));
                }
            }
            case ITEMS -> {
                final boolean theirs = adena.remove(row.get("id")) != null;
                if (!gone && clans.contains(row.get("owner_id"))) {
                    adena.put(row.get("id"), Long.parseLong(row.get("count")));
                    return true;
                }
                return theirs;
            }
            default -> {}
        }
        return false;
    }

    /** @param paidUntil as the database writes it: a later time is a greater text */
    private record Owned(String clan, String paidUntil) {
        private static final Owned BY_NOBODY = new Owned(null, "");
    }

    /** @param seller {@code null} when the hall is not for sale, empty for a hall of the server */
    private record Sale(Map<String, Long> bids, Optional<String> seller, Owned owned) {
        private boolean isOver() {
            return seller == null;
        }

        private boolean isOfAClan() {
            return seller != null && seller.isPresent();
        }
    }
}
