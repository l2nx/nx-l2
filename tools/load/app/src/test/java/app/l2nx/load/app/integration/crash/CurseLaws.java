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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * A cursed weapon, its row and the curse of its holder come and go in one commit, and afterwards the holder has the karma
 * and the PK count of before.
 */
final class CurseLaws {
    static final int WEAPON = 8_190;
    /** Of the holder without the weapon. */
    static final int PK_KILLS = 3;

    static final int KARMA_OF_THE_CURSE = 9_999_999;

    private static final String CHARACTERS = "game.characters";
    private static final String ITEMS = "game.items";
    private static final String WEAPONS = "game.cursed_weapons";

    /** The owners of the weapon by its id. */
    private final Map<String, String> weapons = new HashMap<>();

    private String holder;
    private String holderOfTheRow;
    private int karma;
    private int pkKills;
    private boolean cursed;
    private int curses;
    private boolean begun;
    private String violation;

    @Builder
    private record State(long weapons, boolean hasRow, int karma, int pkKills) {
        private boolean isFree() {
            return weapons == 0 && !hasRow && karma == 0 && pkKills == PK_KILLS;
        }

        private boolean isCursed() {
            return weapons == 1 && hasRow && karma == KARMA_OF_THE_CURSE;
        }
    }

    /** @return the commit without the weapon, for the laws of all others */
    Commit accept(Commit commit) {
        final List<RowChange> ofOthers = new ArrayList<>();
        for (RowChange change : commit.changes()) {
            if (!apply(change)) {
                ofOthers.add(change);
            }
        }
        if (begun && violation == null) {
            final State state = State.builder()
                    .weapons(weapons.values().stream().filter(holder::equals).count())
                    .hasRow(holder.equals(holderOfTheRow))
                    .karma(karma)
                    .pkKills(pkKills)
                    .build();
            if (state.isCursed() && !cursed) {
                curses++;
            }
            cursed = state.isCursed();
            if (!state.isCursed() && !state.isFree()) {
                violation = "Commit %d (transaction %d): neither cursed nor free: %s\n%s"
                        .formatted(
                                commit.number(),
                                commit.transactionId(),
                                state,
                                commit.changes().stream()
                                        .map(RowChange::toString)
                                        .collect(Collectors.joining("\n")));
            }
        }
        begun |= commit.marks().contains(StreamMark.CURSED_STORED);
        return commit.toBuilder().changes(ofOthers).build();
    }

    boolean hasBegun() {
        return begun;
    }

    /** How often the weapon was stored with the holder. */
    int curses() {
        return curses;
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    /** @return whether it is about the weapon */
    private boolean apply(RowChange change) {
        final Map<String, String> row = change.columns();
        final boolean gone = change.kind() == RowChange.Kind.DELETE;
        switch (change.table()) {
            case CHARACTERS -> {
                if (!gone && CurseScenes.HOLDER.equals(row.get("name"))) {
                    holder = row.get("id");
                    karma = Integer.parseInt(row.get("karma"));
                    pkKills = Integer.parseInt(row.get("pk_kills"));
                }
            }
            case WEAPONS -> {
                if (Integer.parseInt(row.get("item_template_id")) == WEAPON) {
                    holderOfTheRow = gone ? null : row.get("character_id");
                }
            }
            case ITEMS -> {
                final boolean known = weapons.containsKey(row.get("id"));
                weapons.remove(row.get("id"));
                if (!gone && Integer.parseInt(row.get("item_template_id")) == WEAPON) {
                    weapons.put(row.get("id"), row.get("owner_id"));
                    return true;
                }
                return known;
            }
            default -> {}
        }
        return false;
    }
}
