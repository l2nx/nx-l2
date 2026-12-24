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
 * A clan is registered for a siege in the commit that takes the price from its leader, and stays registered. For a fortress that
 * commit has the date of the siege, for a hall the flag of the clan: without them a restart would drop the registration.
 */
final class RegistrationLaws {
    /** In adena. */
    static final long PRICE_OF_A_FORTRESS = 250_000;
    /** One is the price of the hall: a trainer license. */
    static final int CERTIFICATE = 8_293;

    static final long PRICE_OF_A_HALL = 1;

    private final String ofTheFortress;
    private final String ofTheHall;
    private final int fort;
    private final int hall;

    /** By id: the name. */
    private final Map<String, String> leaders = new HashMap<>();
    /** By id: the name of the leader. */
    private final Map<String, String> clans = new HashMap<>();
    /** By id of the item. */
    private final Map<String, Purse> purses = new HashMap<>();

    private final Set<String> registered = new HashSet<>();
    private final Set<String> flags = new HashSet<>();
    private String date;
    private boolean begun;
    private String violation;

    private record Purse(String leader, long count) {}

    RegistrationLaws(String ofTheFortress, int fort, String ofTheHall, int hall) {
        this.ofTheFortress = ofTheFortress;
        this.fort = fort;
        this.ofTheHall = ofTheHall;
        this.hall = hall;
    }

    /** @return the commit without what the two leaders pay with, for the laws of all others */
    Commit accept(Commit commit) {
        final Map<String, Long> before = purseByLeader();
        final Set<String> registeredBefore = Set.copyOf(registered);
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final Map<String, Long> now = purseByLeader();
            for (String leader : List.of(ofTheFortress, ofTheHall)) {
                final long given = before.getOrDefault(leader, 0L) - now.getOrDefault(leader, 0L);
                final String broken =
                        broken(leader, given, registeredBefore.contains(leader), registered.contains(leader));
                if (broken != null) {
                    violation = "Commit %d (transaction %d): %s%n%s"
                            .formatted(
                                    commit.number(),
                                    commit.transactionId(),
                                    broken,
                                    commit.changes().stream()
                                            .map(RowChange::toString)
                                            .collect(Collectors.joining("\n")));
                }
            }
        }
        begun |= commit.marks().contains(StreamMark.REGISTRANTS_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    /** @return what is wrong, {@code null} for nothing */
    private String broken(String leader, long given, boolean before, boolean now) {
        if (before && !now) {
            return "the clan of " + leader + " is not registered any more";
        }
        final long price = leader.equals(ofTheHall) ? PRICE_OF_A_HALL : PRICE_OF_A_FORTRESS;
        if (given != (before == now ? 0 : price)) {
            return "%s has paid %d, and its clan is registered: %s before, %s now"
                    .formatted(leader, given, before, now);
        }
        if (now && (leader.equals(ofTheHall) ? !flags.contains(leader) : date == null)) {
            return "the clan of " + leader + " is registered without a date or a flag";
        }
        return null;
    }

    boolean hasBegun() {
        return begun;
    }

    /** The leaders whose clans are registered. */
    Set<String> registered() {
        return Set.copyOf(registered);
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private Map<String, Long> purseByLeader() {
        return purses.values().stream().collect(Collectors.toMap(Purse::leader, Purse::count, Long::sum));
    }

    /** @return whether it is about what one of the leaders pays with */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case "game.characters" -> {
                if (!gone && (ofTheFortress.equals(row.get("name")) || ofTheHall.equals(row.get("name")))) {
                    leaders.put(row.get("id"), row.get("name"));
                }
            }
            case "game.clans" -> {
                if (!gone && leaders.containsKey(row.get("leader_character_id"))) {
                    clans.put(row.get("id"), leaders.get(row.get("leader_character_id")));
                }
            }
            case "game.items" -> {
                final boolean theirs = purses.remove(row.get("id")) != null;
                final String leader = gone ? null : leaders.get(row.get("owner_id"));
                if (leader != null && Integer.parseInt(row.get("item_template_id")) == currencyOf(leader)) {
                    purses.put(row.get("id"), new Purse(leader, Long.parseLong(row.get("count"))));
                    return true;
                }
                return theirs;
            }
            case "game.fort_states" -> {
                if (!gone && Integer.parseInt(row.get("fort_id")) == fort) {
                    date = row.get("siege_at");
                }
            }
            case "game.fort_siege_clans" -> applyClan(registered, row, "fort_id", fort, gone);
            case "game.clan_hall_siege_attackers" -> applyClan(registered, row, "clan_hall_id", hall, gone);
            case "game.siegable_hall_flag_war_attackers" -> applyClan(flags, row, "clan_hall_id", hall, gone);
            default -> {}
        }
        return false;
    }

    private int currencyOf(String leader) {
        return leader.equals(ofTheHall) ? CERTIFICATE : SeededItems.ADENA;
    }

    private void applyClan(Set<String> leadersOfClans, Map<String, String> row, String column, int id, boolean gone) {
        final String leader = clans.get(row.get("clan_id"));
        if (leader == null || Integer.parseInt(row.get(column)) != id) {
            return;
        }
        if (gone) {
            leadersOfClans.remove(leader);
        } else {
            leadersOfClans.add(leader);
        }
    }
}
