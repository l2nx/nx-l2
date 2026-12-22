/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.persistence.aggregate.AggregateHolds;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The holds of the write-behind, which exists only once its loop does. */
@Component
class WorldAggregateHolds implements AggregateHolds {
    @Override
    public void hold(Set<UUID> aggregateIds, Runnable held, Runnable refused) {
        WorldPartition.writeBehind().hold(aggregateIds, held, refused);
    }

    @Override
    public void end(Set<UUID> aggregateIds) {
        WorldPartition.writeBehind().end(aggregateIds);
    }
}
