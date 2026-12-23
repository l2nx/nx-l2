/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import lombok.Builder;

/**
 * A saved key that disappeared is a delete of its saved row, or, when the row moved to another aggregate, a release:
 * it leaves the saved-rows without a write.
 *
 * @param replaced the saved row in the place of each updated one
 * @param unstored the destroyed keys without a row to delete: this save settles them, and no mark made after its diff
 * @param state the state of the part these changes were taken from, {@code null} for a part without one
 * @param refused whether the database refused a value of the aggregate, so that its next save compares with the database
 */
@Builder(toBuilder = true)
public record RowChanges<K, R>(
        Map<K, R> inserts,
        Map<K, R> updates,
        Map<K, R> replaced,
        Map<K, R> deletes,
        Set<K> releases,
        Set<K> unstored,
        Object state,
        boolean refused) {
    public RowChanges {
        inserts = Map.copyOf(inserts);
        updates = Map.copyOf(updates);
        replaced = Map.copyOf(replaced);
        deletes = Map.copyOf(deletes);
        releases = Set.copyOf(releases);
        unstored = Set.copyOf(unstored);
    }

    /** Of a part whose state is the one of its last commit. */
    static <K, R> RowChanges<K, R> none(Object state) {
        return new RowChanges<>(Map.of(), Map.of(), Map.of(), Map.of(), Set.of(), Set.of(), state, false);
    }

    public static <K, R> RowChanges<K, R> of(Map<K, R> saved, Map<K, R> current) {
        return of(saved, current, key -> true);
    }

    /** @param destroyed whether a saved key that disappeared is deleted rather than released */
    public static <K, R> RowChanges<K, R> of(Map<K, R> saved, Map<K, R> current, Predicate<K> destroyed) {
        final Map<K, R> inserts = new HashMap<>();
        final Map<K, R> updates = new HashMap<>();
        final Map<K, R> replaced = new HashMap<>();
        current.forEach((key, row) -> {
            final R savedRow = saved.get(key);
            if (savedRow == null) {
                inserts.put(key, row);
            } else if ((row != savedRow) && !row.equals(savedRow)) {
                updates.put(key, row);
                replaced.put(key, savedRow);
            }
        });
        final Map<K, R> deletes = new HashMap<>();
        final Set<K> releases = new HashSet<>();
        saved.forEach((key, row) -> {
            if (current.containsKey(key)) {
                return;
            }
            if (destroyed.test(key)) {
                deletes.put(key, row);
            } else {
                releases.add(key);
            }
        });
        return new RowChanges<>(inserts, updates, replaced, deletes, releases, Set.of(), null, false);
    }

    /** Whether the save has nothing to write; releases need no write. */
    public boolean isEmpty() {
        return inserts.isEmpty() && updates.isEmpty() && deletes.isEmpty();
    }
}
