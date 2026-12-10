/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.List;
import java.util.UUID;

/** An entity saved as a whole on its own window; every persisted row has exactly one owner aggregate. */
public interface Aggregate {
    UUID id();

    /** The {@code aggregate} tag of the persistence meters: {@code character}, {@code account}. */
    String type();

    /** In parent-to-child order of the foreign keys: upserts run in this order, deletes in reverse. */
    List<AggregatePart<?, ?>> parts();
}
