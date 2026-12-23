/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * One bean per table in which a slice keeps rows of a character. The load reads it, {@link PlayerLifecycle#loaded}
 * hands the rows to the slice, and a save compares {@link #rows} with what was saved last.
 *
 * @param <K> the primary key of a row
 */
public interface PlayerTable<K, R> {
    String name();

    /** Runs off the loop, in the transaction that reads the whole character. */
    default List<R> read(UUID characterId) {
        return read(List.of(characterId));
    }

    /** The rows of many: a save after a failure compares all its characters with what is stored of them. */
    List<R> read(Collection<UUID> characterIds);

    UUID characterOf(R row);

    K key(R row);

    /** What the table has to hold now, taken from the component on the loop. */
    List<R> rows(Player player);

    /** On the loop. A table whose rows come from an immutable value takes that only, and they are built off the loop. */
    default Snapshot<K, R> take(Player player) {
        return Snapshot.of(Snapshot.index(rows(player), this::key));
    }

    /**
     * An immutable value that every change of the rows replaces whole: while it is the instance of the last commit, a save
     * does not ask for the rows. {@code null} for a table without one.
     */
    default Object state(Player player) {
        return null;
    }
}
