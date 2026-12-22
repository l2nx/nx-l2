/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Of a part whose rows are built on the loop. */
record TakenRows<K, R>(Map<K, R> rows) implements Snapshot<K, R> {
    @Override
    public Set<K> keys() {
        return rows.keySet();
    }

    @Override
    public Map<K, R> rows(Function<K, R> saved) {
        return rows;
    }
}
