/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/** Apart from the Olympiad: a claim would compare every noble with the database. */
@Builder(toBuilder = true)
public record OlympiadPassesAggregate(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
    public static final String TYPE = "olympiad-passes";

    public OlympiadPassesAggregate {
        parts = List.copyOf(parts);
    }

    @Override
    public String type() {
        return TYPE;
    }
}
