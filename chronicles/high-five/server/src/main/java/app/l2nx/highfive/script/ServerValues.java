/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.TemplatePartWriter;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.model.ScriptValueName;
import app.l2nx.highfive.script.model.ScriptValues;
import app.l2nx.highfive.script.repository.ServerScriptValue;
import app.l2nx.highfive.script.repository.ServerScriptValueRepository;
import app.l2nx.highfive.script.repository.ServerScriptValuesAggregate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Component;

/** What {@link ServerValue} keeps. */
@Component
@SingleWriter
public class ServerValues {
    // Static bridge for the constants of the scripts, which are no beans: bound before the loop runs its first pass.
    private static ServerValues current;

    private final ServerScriptValueRepository repository;
    private final JdbcAggregateOperations template;
    private ScriptValues values = ScriptValues.NONE;

    public ServerValues(ServerScriptValueRepository repository, JdbcAggregateOperations template) {
        this.repository = repository;
        this.template = template;
        current = this;
    }

    static ServerValues current() {
        return current;
    }

    /** Before the scripts, which read them as they load. */
    @StartupPass
    public void load() {
        WorldPartition.assertOwner();
        final List<ServerScriptValue> stored = repository.findAll();
        values = new ScriptValues(
                stored.stream().collect(Collectors.toMap(ServerScriptValue::name, ServerScriptValue::value)));
        WorldPartition.writeBehind()
                .register(new ServerScriptValuesAggregate(
                        AggregateIds.named(ServerScriptValuesAggregate.TYPE),
                        List.of(AggregatePart.keyed(
                                "server_script_values",
                                stored,
                                this::rows,
                                ServerScriptValue::id,
                                new TemplatePartWriter<>(template),
                                repository::findAll))));
    }

    private List<ServerScriptValue> rows() {
        return values.byName().entrySet().stream()
                .map(value -> ServerScriptValue.of(value.getKey(), value.getValue()))
                .toList();
    }

    long get(ScriptValueName name) {
        WorldPartition.assertOwner();
        return values.get(name);
    }

    void set(ScriptValueName name, long value) {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A write of " + name);
        values = values.with(name, value);
    }
}
