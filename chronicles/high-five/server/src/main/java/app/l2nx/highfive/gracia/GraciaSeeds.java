/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.gracia;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.gracia.repository.GraciaSeedRepository;
import app.l2nx.highfive.gracia.repository.GraciaSeedRow;
import app.l2nx.highfive.gracia.repository.GraciaSeedsAggregate;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/** The state of the seeds of Gracia, over a restart. */
@Component
@SingleWriter
public class GraciaSeeds {
    // Static bridge for the managers of the seeds, which are no beans: bound before the loop runs its first pass.
    private static GraciaSeeds current;

    private final GraciaSeedRepository repository;
    private final JdbcAggregateOperations template;
    private final Map<GraciaSeed, SeedState> states = new EnumMap<>(GraciaSeed.class);

    public GraciaSeeds(GraciaSeedRepository repository, JdbcAggregateOperations template) {
        this.repository = repository;
        this.template = template;
        current = this;
    }

    /** Before the managers of the seeds. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<GraciaSeedRow> stored = repository.findAll();
        stored.forEach(row -> states.put(row.seed(), row.state()));
        WorldPartition.writeBehind()
                .register(new GraciaSeedsAggregate(
                        AggregateIds.named(GraciaSeedsAggregate.TYPE),
                        List.of(AggregatePart.keyed(
                                "gracia_seeds",
                                stored,
                                this::rows,
                                GraciaSeedRow::seed,
                                new TemplatePartWriter<>(template),
                                repository::findAll))));
    }

    public static SeedState of(GraciaSeed seed) {
        WorldPartition.assertOwner();
        return current.states.getOrDefault(seed, SeedState.FIRST);
    }

    public static void set(GraciaSeed seed, SeedState state) {
        WorldPartition.assertOwner();
        current.states.put(seed, state);
    }

    private List<GraciaSeedRow> rows() {
        return states.entrySet().stream()
                .map(state -> GraciaSeedRow.of(state.getKey(), state.getValue()))
                .toList();
    }
}
