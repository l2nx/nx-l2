/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository;

import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import lombok.Builder;

/**
 * Writes a part through a repository's row upsert and delete: a row is written as given, so an insert and an update are
 * the same statement.
 */
@Builder(toBuilder = true)
public record UpsertPartWriter<R>(Consumer<R> upsert, Consumer<R> delete) implements PartWriter<R> {
    @Override
    public List<R> insert(List<R> rows) {
        rows.forEach(upsert);
        return rows;
    }

    @Override
    public List<R> update(List<R> rows) {
        rows.forEach(upsert);
        return rows;
    }

    @Override
    public void delete(Collection<R> rows) {
        rows.forEach(delete);
    }
}
