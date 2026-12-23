/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.persistence.aggregate.HolderReader;
import app.l2nx.engine.core.persistence.aggregate.StoredTable;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** A table of rows that each belong to one character for good. */
record CharacterRows<K, R>(
        Function<Collection<UUID>, ? extends Collection<R>> rows, Function<R, UUID> character, Function<R, K> key)
        implements StoredTable<K, R> {
    static <K, R> HolderReader<K, R> of(
            UUID characterId,
            Function<Collection<UUID>, ? extends Collection<R>> rows,
            Function<R, UUID> character,
            Function<R, K> key) {
        return new HolderReader<>(characterId, new CharacterRows<>(rows, character, key));
    }

    @Override
    public Collection<R> read(Set<UUID> holders, Set<K> held) {
        return rows.apply(holders);
    }

    @Override
    public UUID holderOf(R row) {
        return character.apply(row);
    }

    @Override
    public K keyOf(R row) {
        return key.apply(row);
    }
}
