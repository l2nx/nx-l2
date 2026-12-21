/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Ids of aggregates keyed by static data (castle 5) or alone of their type (the territory war): the id is only the key
 * of the write-behind and in-flight registries and is never stored, so a name-based UUID serves.
 */
public final class AggregateIds {
    private AggregateIds() {}

    public static UUID named(String type, int id) {
        return named(type + ":" + id);
    }

    public static UUID named(String type) {
        return UUID.nameUUIDFromBytes(type.getBytes(StandardCharsets.UTF_8));
    }
}
