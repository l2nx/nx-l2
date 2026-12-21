/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

@Builder(toBuilder = true)
public record AccountPremiumAggregate(UUID id, List<AggregatePart<?, ?>> parts) implements Aggregate {
    public static final String TYPE = "account-premium";

    public AccountPremiumAggregate {
        parts = List.copyOf(parts);
    }

    public static UUID forAccount(UUID accountId) {
        return AggregateIds.named(TYPE + ":" + accountId);
    }

    @Override
    public String type() {
        return TYPE;
    }
}
