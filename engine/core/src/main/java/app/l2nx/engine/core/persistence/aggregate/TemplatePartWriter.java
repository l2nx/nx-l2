/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import java.util.Collection;
import java.util.List;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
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

    /** @throws OptimisticLockingFailureException when a row is no longer there: the template would pass over it */
    @Override
    public List<R> update(List<R> rows) {
        rows.forEach(this::update);
        return rows;
    }

    @SuppressWarnings("unchecked") // The class of a row is the entity it is.
    private void update(R row) {
        final Class<R> type = (Class<R>) row.getClass();
        if (!template.getDataAccessStrategy().update(row, type)) {
            final RelationalPersistentEntity<?> entity =
                    template.getConverter().getMappingContext().getRequiredPersistentEntity(type);
            throw new OptimisticLockingFailureException("%s has no row %s to update"
                    .formatted(
                            entity.getQualifiedTableName(),
                            entity.getIdentifierAccessor(row).getIdentifier()));
        }
    }

    @Override
    public void delete(Collection<R> rows) {
        template.deleteAll(rows);
    }
}
