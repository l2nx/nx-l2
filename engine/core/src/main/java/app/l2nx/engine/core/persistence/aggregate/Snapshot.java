/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The rows of a part at one moment. It is taken on the loop, where it should only pick up references to values that never
 * change, and read by the writer, which builds the rows from them. With two methods it is no lambda: what one captures no
 * architecture rule can see.
 */
public interface Snapshot<K, R> {
    static <K, R> Snapshot<K, R> of(Map<K, R> rows) {
        return new TakenRows<>(rows);
    }

    static <K, R> Map<K, R> index(Collection<R> rows, Function<R, K> key) {
        final Map<K, R> indexed = new HashMap<>();
        rows.forEach(row -> indexed.put(key.apply(row), row));
        return indexed;
    }

    /** On the loop. */
    Set<K> keys();

    /**
     * On any thread; it reads nothing the loop may change meanwhile.
     *
     * @param saved the row last saved of a key, {@code null} for none: given back when it still is the row of now, it saves
     *     the comparison
     */
    Map<K, R> rows(Function<K, R> saved);
}
