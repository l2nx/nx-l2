/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A castle siege is under way as long as it has its row. The commit that takes the row holds all of its end: the reward of the
 * clans, the date of the next siege, nobody registered, nothing in ruins. No other commit rewards them. What has fallen lies in
 * ruins until the end, unless the castle has got another owner.
 */
final class SiegeLaws {
    private static final String CASTLES = "game.castle_states";
    private static final String CLANS = "game.clans";
    private static final String SIEGES = "game.castle_sieges";
    private static final String REGISTERED = "game.castle_siege_clans";
    private static final String RUINS = "game.castle_siege_ruins";
    private static final String HEADQUARTERS = "game.castle_siege_headquarters";

    private final int castle;

    /** Of every clan: points and Blood Alliances. */
    private final Map<String, String> rewards = new HashMap<>();

    private final Set<String> registered = new HashSet<>();
    private final Set<String> ruins = new HashSet<>();
    private final Set<String> headquarters = new HashSet<>();
    private String owner;
    private String date;
    private String firstOwner;
    private boolean underWay;

    private boolean begun;
    private int ends;
    private int newOwners;
    private String violation;

    SiegeLaws(int castle) {
        this.castle = castle;
    }

    Commit accept(Commit commit) {
        final boolean before = underWay;
        final String ownerBefore = owner;
        final String dateBefore = date;
        final Set<String> ruinsBefore = Set.copyOf(ruins);
        final Set<String> headquartersBefore = Set.copyOf(headquarters);
        final Set<String> parties = parties();
        final Map<String, String> rewardsBefore = Map.copyOf(rewards);
        commit.changes().forEach(this::apply);
        if (violation != null) {
            return commit;
        }

        final boolean rewarded = parties.stream()
                .anyMatch(clan -> !rewards.getOrDefault(clan, "").equals(rewardsBefore.get(clan)));
        if (before && underWay) {
            final boolean taken = owner != null && !owner.equals(ownerBefore);
            if (taken) {
                newOwners++;
            }
            // A new owner has all of it whole, and that comes with the castle: in between, a crash would lose it.
            if (taken ? !ruins.isEmpty() : !ruins.containsAll(ruinsBefore)) {
                broken(
                        commit,
                        "what had fallen: %s became %s, the castle is %s"
                                .formatted(ruinsBefore, ruins, taken ? "taken" : "not taken"));
            }
            // Nobody in the test fells one; only the one attacker who takes the castle has none any more.
            if (taken ? !headquarters.isEmpty() : !headquarters.containsAll(headquartersBefore)) {
                broken(
                        commit,
                        "headquarters: %s became %s, the castle is %s"
                                .formatted(headquartersBefore, headquarters, taken ? "taken" : "not taken"));
            }
            if (rewarded) {
                broken(commit, "a reward before the end");
            }
        } else if (before) {
            ends++;
            if (!rewarded) {
                broken(commit, "an end without a reward");
            } else if (dateBefore == null || dateBefore.equals(date)) {
                broken(commit, "an end that leaves the date of the siege at " + date);
            } else if (!registered.isEmpty() || !ruins.isEmpty() || !headquarters.isEmpty()) {
                broken(commit, "an end that leaves %s, %s, %s".formatted(registered, ruins, headquarters));
            }
        } else if (underWay) {
            begun = true;
        } else if (begun && rewarded) {
            broken(commit, "a reward after the end");
        }
        return commit;
    }

    boolean hasBegun() {
        return begun;
    }

    int ends() {
        return ends;
    }

    /** How often the castle has got another owner in a siege. */
    int newOwners() {
        return newOwners;
    }

    Set<String> ruins() {
        return Set.copyOf(ruins);
    }

    int headquarters() {
        return headquarters.size();
    }

    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private Set<String> parties() {
        final Set<String> clans = new HashSet<>();
        if (owner != null) {
            clans.add(owner);
        }
        if (firstOwner != null) {
            clans.add(firstOwner);
        }
        return clans;
    }

    private void broken(Commit commit, String law) {
        violation = "Commit %d (transaction %d): %s%n%s"
                .formatted(
                        commit.number(),
                        commit.transactionId(),
                        law,
                        commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        if (change.table().equals(CLANS)) {
            rewards.put(row.get("id"), row.get("reputation_score") + " " + row.get("blood_alliance_count"));
            return;
        }
        if (!String.valueOf(castle).equals(row.get("castle_id"))) {
            return;
        }
        switch (change.table()) {
            case CASTLES -> {
                owner = row.get("owner_clan_id");
                date = row.get("siege_at");
            }
            case SIEGES -> {
                underWay = !gone;
                if (!gone) {
                    firstOwner = row.get("first_owner_clan_id");
                }
            }
            case REGISTERED -> put(registered, row.get("clan_id"), gone);
            case RUINS -> put(ruins, row.get("structure") + " " + row.get("structure_id"), gone);
            case HEADQUARTERS ->
                put(
                        headquarters,
                        "%s %s %s %s".formatted(row.get("clan_id"), row.get("x"), row.get("y"), row.get("z")),
                        gone);
            default -> {}
        }
    }

    private static void put(Set<String> rows, String key, boolean gone) {
        if (gone) {
            rows.remove(key);
        } else {
            rows.add(key);
        }
    }
}
