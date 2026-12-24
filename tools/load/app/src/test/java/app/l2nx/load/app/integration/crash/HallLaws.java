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
import java.util.stream.Collectors;

/**
 * Clans bid for one hall with the adena of their warehouses. In each commit the warehouses change by exactly what the bids
 * in it explain: a bid is taken whole, a bid that goes comes back but for a tenth, that of the winner does not come back.
 * The hall has an owner once its sale is gone, and the first lease is taken once.
 */
final class HallLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String ITEMS = "game.items";
    private static final String BIDS = "game.clan_hall_auction_bids";
    private static final String HALLS = "game.clan_hall_states";

    private final Set<String> names;
    private final int hall;
    private final long lease;

    private final Set<String> leaders = new HashSet<>();
    private final Set<String> clans = new HashSet<>();
    private final Map<String, Long> adena = new HashMap<>();
    private final Map<String, Long> bids = new HashMap<>();
    private String owner;
    private boolean paid;
    private boolean begun;
    private String violation;

    HallLaws(Set<String> names, int hall, long lease) {
        this.names = Set.copyOf(names);
        this.hall = hall;
        this.lease = lease;
    }

    /** What a clan gets back of a bid. */
    static long returned(long bid) {
        return (long) (bid * 0.9);
    }

    /** @return the commit without what the clans hold, for the laws of all others */
    Commit accept(Commit commit) {
        final long adenaBefore = sum(adena);
        final Map<String, Long> bidsBefore = Map.copyOf(bids);
        final String ownerBefore = owner;
        final boolean paidBefore = paid;
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final boolean sold = ownerBefore == null && owner != null;
            long explained = paid && !paidBefore ? -lease : 0;
            for (String clan : clans) {
                final long before = bidsBefore.getOrDefault(clan, 0L);
                final long after = bids.getOrDefault(clan, 0L);
                final boolean won = sold && clan.equals(owner);
                explained += after > 0 || won ? (won ? 0 : before - after) : returned(before);
            }
            final long changed = sum(adena) - adenaBefore;
            final List<String> broken = new ArrayList<>();
            if (changed != explained) {
                broken.add("the warehouses have %d adena more, and the bids explain %d".formatted(changed, explained));
            }
            if (sold && (!bids.isEmpty() || !bidsBefore.containsKey(owner))) {
                broken.add("the hall goes to %s, the bids were %s and are %s".formatted(owner, bidsBefore, bids));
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

    boolean hasBegun() {
        return begun;
    }

    boolean isSold() {
        return owner != null;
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
            case BIDS -> {
                if (Integer.parseInt(row.get("clan_hall_id")) == hall) {
                    if (gone) {
                        bids.remove(row.get("clan_id"));
                    } else {
                        bids.put(row.get("clan_id"), Long.parseLong(row.get("bid_amount")));
                    }
                }
            }
            case HALLS -> {
                if (Integer.parseInt(row.get("clan_hall_id")) == hall) {
                    owner = gone ? null : row.get("owner_clan_id");
                    paid = !gone && "true".equals(row.get("paid"));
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
}
