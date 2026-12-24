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
 * A siege of a fortress is under way as long as it has its row, and begins once, however often the server starts in it. What
 * has fallen lies in ruins until the end. The commit that takes the row holds the new owner, if there is one, and leaves
 * neither ruins nor headquarters; no other commit changes the owner. The date of the next siege comes only when the clans of
 * this one are gone: together they would begin it again.
 */
final class FortSiegeLaws {
    private static final String FORTS = "game.fort_states";
    private static final String SIEGES = "game.fort_sieges";
    private static final String REGISTERED = "game.fort_siege_clans";
    private static final String RUINS = "game.fort_siege_ruins";
    private static final String HEADQUARTERS = "game.fort_siege_headquarters";

    private final int fort;

    private final Set<String> registered = new HashSet<>();
    private final Set<String> ruins = new HashSet<>();
    private final Set<String> headquarters = new HashSet<>();
    private Set<String> clansOfTheSiege = Set.of();
    private String owner;
    private String date;
    private String beganAt;

    private int begins;
    private int ends;
    private String violation;

    FortSiegeLaws(int fort) {
        this.fort = fort;
    }

    Commit accept(Commit commit) {
        final String beganBefore = beganAt;
        final String ownerBefore = owner;
        final boolean hadBegun = begins > 0;
        final Set<String> ruinsBefore = Set.copyOf(ruins);
        final Set<String> headquartersBefore = Set.copyOf(headquarters);
        final Set<String> registeredBefore = Set.copyOf(registered);
        commit.changes().forEach(this::apply);
        if (violation != null) {
            return commit;
        }

        final boolean over = (beganBefore != null) && (beganAt == null);
        if ((beganAt != null) && !beganAt.equals(beganBefore)) {
            begins++;
            if (begins > 1) {
                broken(commit, "the siege has begun again");
            }
        }
        if ((beganBefore != null) && (beganAt != null) && !ruins.containsAll(ruinsBefore)) {
            broken(commit, "what had fallen stands again: %s became %s".formatted(ruinsBefore, ruins));
        }
        // Nobody in the test fells one.
        if ((beganBefore != null) && (beganAt != null) && !headquarters.containsAll(headquartersBefore)) {
            broken(
                    commit,
                    "headquarters are gone before the end: %s became %s".formatted(headquartersBefore, headquarters));
        }
        if (over) {
            ends++;
            clansOfTheSiege = registeredBefore;
            if (!ruins.isEmpty() || !headquarters.isEmpty()) {
                broken(commit, "an end that leaves %s, %s".formatted(ruins, headquarters));
            }
        }
        // Where the stream begins the fortress has its owner already.
        if (hadBegun && !over && !Objects.equals(owner, ownerBefore)) {
            broken(commit, "the owner became %s without the end of the siege".formatted(owner));
        }
        if ((ends > 0) && (date != null) && registered.stream().anyMatch(clansOfTheSiege::contains)) {
            broken(commit, "the next siege at %s has the clans of the last one: %s".formatted(date, registered));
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

    Set<String> ruins() {
        return Set.copyOf(ruins);
    }

    int headquarters() {
        return headquarters.size();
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
        if (!String.valueOf(fort).equals(row.get("fort_id"))) {
            return;
        }
        switch (change.table()) {
            case FORTS -> {
                owner = row.get("owner_clan_id");
                date = row.get("siege_at");
            }
            case SIEGES -> beganAt = gone ? null : row.get("began_at");
            case REGISTERED -> put(registered, row.get("clan_id"), gone);
            case RUINS -> put(ruins, row.get("door_id"), gone);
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
