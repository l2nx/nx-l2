/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A war of the flags in a clan hall is under way as long as the hall has its begin, and begins once, however often the server
 * starts in it. A clan that is out stays out. The commit of the end holds all of it: the new owner, the date of the next war,
 * nobody registered; no other commit changes the owner.
 */
final class FlagWarLaws {
    private static final String HALLS = "game.siegable_clan_hall_states";
    private static final String REGISTERED = "game.clan_hall_siege_attackers";
    private static final String FLAGS = "game.siegable_hall_flag_war_attackers";
    private static final String MEMBERS = "game.siegable_hall_flag_war_attacker_members";

    private final int hall;

    private final Set<String> registered = new HashSet<>();
    private final Set<String> flags = new HashSet<>();
    private final Set<String> members = new HashSet<>();
    private String owner;
    private String date;
    private String beganAt;

    private int begins;
    private int ends;
    private String violation;

    FlagWarLaws(int hall) {
        this.hall = hall;
    }

    Commit accept(Commit commit) {
        final String beganBefore = beganAt;
        final String ownerBefore = owner;
        final boolean hadBegun = begins > 0;
        final String dateBefore = date;
        final Set<String> flagsBefore = Set.copyOf(flags);
        commit.changes().forEach(this::apply);
        if (violation != null) {
            return commit;
        }

        final boolean over = (beganBefore != null) && (beganAt == null);
        // The test makes a war older while no server runs, and one that begins again is younger.
        if ((beganAt != null) && (beganBefore == null || beganAt.compareTo(beganBefore) > 0)) {
            begins++;
            if (begins > 1) {
                broken(commit, "the war has begun again");
            }
        }
        // The owner is no challenger: it takes part again after each start.
        if ((beganBefore != null)
                && (beganAt != null)
                && flags.stream().anyMatch(clan -> !flagsBefore.contains(clan) && !clan.equals(owner))) {
            broken(commit, "a clan that was out is back: %s became %s".formatted(flagsBefore, flags));
        }
        if (over) {
            ends++;
            if (Objects.equals(date, dateBefore)) {
                broken(commit, "an end that leaves the date of the war at " + date);
            } else if (!registered.isEmpty() || !flags.isEmpty() || !members.isEmpty()) {
                broken(commit, "an end that leaves %s, %s, %s".formatted(registered, flags, members));
            }
        }
        // Where the stream begins the hall has its owner already.
        if (hadBegun && !over && !Objects.equals(owner, ownerBefore)) {
            broken(commit, "the owner became %s without the end of the war".formatted(owner));
        }
        return commit;
    }

    int begins() {
        return begins;
    }

    int ends() {
        return ends;
    }

    String owner() {
        return owner;
    }

    /** The clans that are still in the war, the owner among them. */
    Set<String> flags() {
        return Set.copyOf(flags);
    }

    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** The first one is told. */
    private void broken(Commit commit, String law) {
        if (violation == null) {
            violation = "Commit %d (transaction %d): %s%n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            law,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    private void apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        if (!String.valueOf(hall).equals(row.get("clan_hall_id"))) {
            return;
        }
        switch (change.table()) {
            case HALLS -> {
                owner = row.get("owner_clan_id");
                date = row.get("next_siege_at");
                beganAt = row.get("siege_began_at");
            }
            case REGISTERED -> put(registered, row.get("clan_id"), gone);
            case FLAGS -> put(flags, row.get("clan_id"), gone);
            case MEMBERS -> put(members, row.get("clan_id") + " " + row.get("character_id"), gone);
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
