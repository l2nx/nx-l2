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
 * What must hold after every commit for a character who has one kind of henna drawn and erased: the hennas and the dyes
 * tell how often it was drawn and erased, and the adena that is gone has to be the fees of exactly that.
 */
final class HennaLaws {
    /** Strength for a warrior. */
    static final int HENNA = 1;

    static final int DYE = 4445;
    static final int DYES_TO_DRAW = 10;
    static final int DYES_GIVEN_BACK = 5;
    static final int DRAW_FEE = 37_000;
    static final int ERASE_FEE = 7_400;

    private static final String CHARACTERS = "game.characters";
    private static final String HENNAS = "game.character_hennas";
    private static final String ITEMS = "game.items";

    private final String name;
    private final Set<String> slots = new HashSet<>();
    private final Map<String, Long> dyes = new HashMap<>();
    private final Map<String, Long> adena = new HashMap<>();
    private String character;
    private State before;
    private String violation;

    HennaLaws(String name) {
        this.name = name;
    }

    /** @return the commit without the dyes and the adena of the character, whom the laws of all items do not know */
    Commit accept(Commit commit) {
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        final State now = new State(slots.size(), sum(dyes), sum(adena));
        if (commit.marks().contains(StreamMark.ENCHANTER_STORED)) {
            before = now;
        }
        if (before != null && violation == null && !isExplained(before, now)) {
            violation = "Commit %d (transaction %d): no drawing and erasing leads from %s to %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            before,
                            now,
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
        if (before != null) {
            before = now;
        }
        return commit.toBuilder().changes(ofOthers).build();
    }

    boolean hasBegun() {
        return before != null;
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
                if (!gone && row.get("name").equals(name)) {
                    character = row.get("id");
                }
            }
            case HENNAS -> {
                if (row.get("character_id").equals(character)) {
                    final String slot = row.get("class_index") + "/" + row.get("slot");
                    slots.remove(slot);
                    if (!gone) {
                        slots.add(slot);
                    }
                }
            }
            case ITEMS -> {
                final String id = row.get("id");
                final boolean known = dyes.remove(id) != null | adena.remove(id) != null;
                if (gone || character == null || !character.equals(row.get("owner_id"))) {
                    return known;
                }
                switch (Integer.parseInt(row.get("item_template_id"))) {
                    case DYE -> dyes.put(id, Long.parseLong(row.get("count")));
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

    private static boolean isExplained(State before, State now) {
        final long more = now.hennas - before.hennas;
        // Each henna that is there took its dyes; what is gone beyond that went with those erased again.
        final long lost = before.dyes - now.dyes - more * DYES_TO_DRAW;
        final long erased = lost / (DYES_TO_DRAW - DYES_GIVEN_BACK);
        final long drawn = more + erased;
        return lost % (DYES_TO_DRAW - DYES_GIVEN_BACK) == 0
                && erased >= 0
                && drawn >= 0
                && before.adena - now.adena == drawn * DRAW_FEE + erased * ERASE_FEE;
    }

    private record State(int hennas, long dyes, long adena) {}
}
