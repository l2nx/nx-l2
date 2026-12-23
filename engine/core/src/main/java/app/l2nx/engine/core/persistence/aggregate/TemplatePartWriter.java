/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.util.Streamable;

/**
 * Writes the entities of a part whose rows never leave their aggregate: the diff tells an insert from an update, so no
 * row is read first and none carries a version.
 */
public final class TemplatePartWriter<R> implements PartWriter<R> {
    private final JdbcAggregateOperations template;

    public TemplatePartWriter(JdbcAggregateOperations template) {
        this.template = template;
    }

    @Override
    public List<R> insert(List<R> rows) {
        return Streamable.of(template.insertAll(rows)).toList();
    }

    @Override
    public List<R> update(List<R> rows) {
        return Streamable.of(template.updateAll(rows)).toList();
    }

    @Override
    public void delete(Collection<R> rows) {
        template.deleteAll(rows);
    }
}
