/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.period;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.repository.ServerPeriod;
import app.l2nx.highfive.period.repository.ServerPeriodRepository;
import app.l2nx.highfive.period.repository.ServerPeriodsAggregate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/** When what the server repeats for all began or ends, over a restart. */
@Component
@SingleWriter
@RequiredArgsConstructor
public class ServerPeriods {
    private final ServerPeriodRepository repository;
    private final JdbcAggregateOperations template;
    private final Map<PeriodKind, Period> periods = new EnumMap<>(PeriodKind.class);

    /** Before those who ask for a period. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<ServerPeriod> stored = repository.findAll();
        stored.forEach(row -> periods.put(row.kind(), row.period()));
        WorldPartition.writeBehind()
                .register(new ServerPeriodsAggregate(
                        AggregateIds.named(ServerPeriodsAggregate.TYPE),
                        List.of(AggregatePart.keyed(
                                "server_periods",
                                stored,
                                this::rows,
                                ServerPeriod::kind,
                                new TemplatePartWriter<>(template),
                                repository::findAll))));
    }

    /** @return {@link Period#NONE} for one that never was */
    public Period of(PeriodKind kind) {
        WorldPartition.assertOwner();
        return periods.getOrDefault(kind, Period.NONE);
    }

    public void set(PeriodKind kind, Period period) {
        WorldPartition.assertOwner();
        periods.put(kind, period);
    }

    private List<ServerPeriod> rows() {
        return periods.entrySet().stream()
                .map(period -> ServerPeriod.of(period.getKey(), period.getValue()))
                .toList();
    }
}
