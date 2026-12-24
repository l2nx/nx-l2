/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** What must hold after every commit for {@link BadgeClient}: either the points of the war are there, or all that is given for them. */
final class BadgeLaws {
    private static final String CHARACTERS = "game.characters";
    private static final String POINTS = "game.character_territory_points";
    private static final String ITEMS = "game.items";

    private static final State NOT_PAID = new State(true, 0, 0);
    private static final State PAID = new State(false, BadgeClient.BADGES, BadgeClient.ADENA);

    private final Map<String, Long> badges = new HashMap<>();
    private final Map<String, Long> adena = new HashMap<>();
    private String character;
    private boolean points;
    private boolean begun;
    private int payments;
    private State before;
    private String violation;

    /** @return the commit without the adena of the character, whom the laws of all items do not know */
    Commit accept(Commit commit) {
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final State now = new State(points, sum(badges), sum(adena));
            if (now.equals(PAID) && NOT_PAID.equals(before)) {
                payments++;
            } else if (!now.equals(PAID) && !now.equals(NOT_PAID)) {
                violation = "Commit %d (transaction %d): %s became %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                before,
                                now,
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
            before = now;
        }
        return commit.toBuilder().changes(ofOthers).build();
    }

    boolean hasBegun() {
        return begun;
    }

    /** How many commits have given the badges. */
    int payments() {
        return payments;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** @return whether the row is a stack of the character */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && row.get("name").equals(BadgeClient.NAME)) {
                    character = row.get("id");
                }
            }
            case POINTS -> {
                if (row.get("character_id").equals(character)) {
                    points = !gone;
                    begun = true;
                }
            }
            case ITEMS -> {
                final String id = row.get("id");
                final boolean known = badges.remove(id) != null | adena.remove(id) != null;
                if (gone || character == null || !character.equals(row.get("owner_id"))) {
                    return known;
                }
                switch (Integer.parseInt(row.get("item_template_id"))) {
                    case BadgeClient.BADGE -> badges.put(id, Long.parseLong(row.get("count")));
                    case SeededItems.ADENA -> adena.put(id, Long.parseLong(row.get("count")));
                    default -> {
                        return false;
                    }
                }
                return true;
            }
            default -> {}
        }
        return false;
    }

    private static long sum(Map<String, Long> stacks) {
        return stacks.values().stream().mapToLong(Long::longValue).sum();
    }

    private record State(boolean points, long badges, long adena) {}
}
