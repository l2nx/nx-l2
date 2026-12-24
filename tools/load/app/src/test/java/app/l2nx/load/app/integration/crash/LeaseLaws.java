/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The functions of a clan hall and of a fortress ask for their fee again and again. The clan warehouse gives it in the commit
 * that has the new end of the period, once for each period that has passed at most. A function whose fee the clan does not
 * have goes away, and costs nothing.
 */
final class LeaseLaws {
    static final Duration PERIOD = Duration.ofSeconds(5);
    /** A timer waits for the period, and its end is told by the clock on the wall: a few milliseconds may be missing. */
    private static final Duration BETWEEN_CLOCKS = Duration.ofMillis(500);
    /** The one that is paid. */
    static final int PAID = 2;

    static final int PAID_FEE = 1_003;
    /** The one the clan cannot pay. */
    static final int UNPAID = 3;

    private static final String CHARACTERS = "game.characters";
    private static final String CLANS = "game.clans";
    private static final String ITEMS = "game.items";
    /** By table: its column with the residence. */
    private static final Map<String, String> FUNCTIONS =
            Map.of("game.clan_hall_functions", "clan_hall_id", "game.fort_functions", "fort_id");

    /** By residence: the name of the leader of its clan. */
    private final Map<Integer, String> leaders;

    private final Map<String, Integer> residencesByLeader = new HashMap<>();
    private final Map<String, Integer> residencesByClan = new HashMap<>();
    private final Map<String, Piece> adena = new HashMap<>();
    private final Map<Integer, Instant> ends = new HashMap<>();
    /** With the function that cannot be paid. */
    private final Set<Integer> unpaid = new HashSet<>();

    private final Map<Integer, Integer> payments = new HashMap<>();
    private String violation;

    private record Piece(int residence, long count) {}

    LeaseLaws(Map<Integer, String> leaders) {
        this.leaders = Map.copyOf(leaders);
    }

    /** @return the commit without the adena of the two clans, for the laws of all others */
    Commit accept(Commit commit) {
        final Map<Integer, Long> adenaBefore = adenaByResidence();
        final Map<Integer, Instant> endsBefore = Map.copyOf(ends);
        final Set<Integer> unpaidBefore = Set.copyOf(unpaid);
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        final Map<Integer, Long> adenaNow = adenaByResidence();
        for (int residence : leaders.keySet()) {
            final Instant before = endsBefore.get(residence);
            if (before == null || violation != null) {
                continue;
            }
            final String broken = broken(
                    before,
                    ends.get(residence),
                    adenaBefore.getOrDefault(residence, 0L) - adenaNow.getOrDefault(residence, 0L));
            if (broken != null) {
                broken(commit, residence, broken);
            } else if (!before.equals(ends.get(residence))) {
                payments.merge(residence, 1, Integer::sum);
            }
            if (unpaid.contains(residence) && !unpaidBefore.contains(residence)) {
                broken(commit, residence, "the function nobody pays for is back");
            }
        }
        return commit.toBuilder().changes(ofOthers).build();
    }

    /** @return what is wrong, {@code null} for nothing */
    private static String broken(Instant before, Instant now, long given) {
        if (now == null) {
            return "the function that is paid is gone";
        }
        final long periods = Duration.between(before, now).plus(BETWEEN_CLOCKS).dividedBy(PERIOD);
        if (now.equals(before) ? given != 0 : given < PAID_FEE || given % PAID_FEE != 0 || given > periods * PAID_FEE) {
            return "the clan has given %d adena, and its period ends at %s instead of %s".formatted(given, now, before);
        }
        return null;
    }

    /** By residence: how many commits have paid its function. */
    Map<Integer, Integer> payments() {
        return Map.copyOf(payments);
    }

    /** The residences that still have the function nobody pays for. */
    Set<Integer> unpaid() {
        return Set.copyOf(unpaid);
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private void broken(Commit commit, int residence, String law) {
        violation = "Commit %d (transaction %d), residence %d: %s%n%s"
                .formatted(
                        commit.number(),
                        commit.transactionId(),
                        residence,
                        law,
                        commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
    }

    private Map<Integer, Long> adenaByResidence() {
        return adena.values().stream().collect(Collectors.toMap(Piece::residence, Piece::count, Long::sum));
    }

    /** @return whether it is about the adena of one of the two clans */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone) {
                    leaders.forEach((residence, name) -> {
                        if (name.equals(row.get("name"))) {
                            residencesByLeader.put(row.get("id"), residence);
                        }
                    });
                }
            }
            case CLANS -> {
                final Integer residence = gone ? null : residencesByLeader.get(row.get("leader_character_id"));
                if (residence != null) {
                    residencesByClan.put(row.get("id"), residence);
                }
            }
            case ITEMS -> {
                final boolean theirs = adena.remove(row.get("id")) != null;
                final Integer residence = gone ? null : residencesByClan.get(row.get("owner_id"));
                if (residence != null && Integer.parseInt(row.get("item_template_id")) == SeededItems.ADENA) {
                    adena.put(row.get("id"), new Piece(residence, Long.parseLong(row.get("count"))));
                    return true;
                }
                return theirs;
            }
            default -> {
                final String column = FUNCTIONS.get(change.table());
                if (column != null && leaders.containsKey(Integer.valueOf(row.get(column)))) {
                    applyFunction(row, Integer.parseInt(row.get(column)), gone);
                }
            }
        }
        return false;
    }

    private void applyFunction(Map<String, String> row, int residence, boolean gone) {
        if (Integer.parseInt(row.get("function_type")) == UNPAID) {
            if (gone) {
                unpaid.remove(residence);
            } else {
                unpaid.add(residence);
            }
        } else if (gone) {
            ends.remove(residence);
        } else {
            ends.put(residence, DatabaseTime.parse(row.get("ends_at")));
        }
    }
}
