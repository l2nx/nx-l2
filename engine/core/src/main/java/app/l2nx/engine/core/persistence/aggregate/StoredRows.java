/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the database holds of several members of a save that is compared with it, each table read by one statement for all of
 * them. Read before the save writes anything, so it is one moment for all.
 */
final class StoredRows {
    private final Map<String, Table<?, ?>> tables = new HashMap<>();

    /** Of one table: every row read, and which of them each holder has. */
    private record Table<K, R>(Map<K, R> rows, Map<UUID, List<K>> ofHolders) {
        private Map<K, R> of(UUID holder, Set<K> held) {
            final Map<K, R> own = new HashMap<>();
            ofHolders.getOrDefault(holder, List.of()).forEach(key -> own.put(key, rows.get(key)));
            for (K key : held) {
                final R row = rows.get(key);
                if (row != null) {
                    own.put(key, row);
                }
            }
            return own;
        }
    }

    static StoredRows read(List<AggregateWriter.Member> members) {
        final Map<String, Request<?, ?>> requests = new HashMap<>();
        for (AggregateWriter.Member member : members) {
            for (int i = 0; i < member.parts().size(); i++) {
                ask(requests, member.parts().get(i), member.frozen().get(i));
            }
        }
        final StoredRows stored = new StoredRows();
        requests.forEach((table, request) -> stored.tables.put(table, request.read()));
        return stored;
    }

    // Parts of one table have its types, and a frozen part is of the part at its index.
    @SuppressWarnings("unchecked")
    private static <K, R> void ask(
            Map<String, Request<?, ?>> requests, AggregatePart<K, R> part, AggregatePart.Frozen<?, ?> frozen) {
        if (part.reader() instanceof HolderReader<K, R> reader) {
            final Request<K, R> request =
                    (Request<K, R>) requests.computeIfAbsent(part.table(), _ -> new Request<>(reader.table()));
            request.holders.add(reader.holder());
            request.held.addAll(part.heldElsewhere((AggregatePart.Frozen<K, R>) frozen));
        }
    }

    /** @return the rows of a part that is not read together with others, too */
    @SuppressWarnings("unchecked")
    <K, R> Map<K, R> of(AggregatePart<K, R> part, AggregatePart.Frozen<K, R> frozen) {
        if (part.reader() instanceof HolderReader<K, R> reader) {
            return ((Table<K, R>) tables.get(part.table())).of(reader.holder(), part.heldElsewhere(frozen));
        }
        return part.storedOf(frozen);
    }

    private static final class Request<K, R> {
        private final StoredTable<K, R> table;
        private final Set<UUID> holders = new HashSet<>();
        private final Set<K> held = new HashSet<>();

        private Request(StoredTable<K, R> table) {
            this.table = table;
        }

        private Table<K, R> read() {
            final Collection<R> read = table.read(holders, held);
            final Map<K, R> rows = HashMap.newHashMap(read.size());
            final Map<UUID, List<K>> ofHolders = new HashMap<>();
            for (R row : read) {
                final K key = table.keyOf(row);
                rows.put(key, row);
                ofHolders
                        .computeIfAbsent(table.holderOf(row), _ -> new ArrayList<>())
                        .add(key);
            }
            return new Table<>(rows, ofHolders);
        }
    }
}
