/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** The rows of one character as they were read, by the {@link PlayerTable} they belong to. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class SavedRows {
    /** A new character has none. */
    public static final SavedRows NONE = new SavedRows(Map.of());

    private final Map<PlayerTable<?, ?>, List<?>> byTable;

    public static SavedRows read(List<PlayerTable<?, ?>> tables, UUID characterId) {
        final Map<PlayerTable<?, ?>, List<?>> byTable = new IdentityHashMap<>();
        tables.forEach(table -> byTable.put(table, table.read(characterId)));
        return new SavedRows(byTable);
    }

    // Safe: only read() fills the map, with the rows of the table itself.
    @SuppressWarnings("unchecked")
    public <R> List<R> of(PlayerTable<?, R> table) {
        return (List<R>) byTable.getOrDefault(table, List.of());
    }
}
