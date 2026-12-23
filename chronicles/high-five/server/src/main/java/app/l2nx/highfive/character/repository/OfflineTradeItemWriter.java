/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.util.Streamable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Matches the nullable key columns with IS NOT DISTINCT FROM, which an update or delete by id cannot. */
@Repository
@RequiredArgsConstructor
public class OfflineTradeItemWriter implements PartWriter<OfflineTradeItem> {
    private static final String UPDATE = """
        UPDATE character_offline_trade_items SET item_count = ?, price = ?, sort_order = ?
        WHERE character_id = ? AND item_id IS NOT DISTINCT FROM ? AND target_id IS NOT DISTINCT FROM ?\
        """;
    private static final String DELETE = """
        DELETE FROM character_offline_trade_items
        WHERE character_id = ? AND item_id IS NOT DISTINCT FROM ? AND target_id IS NOT DISTINCT FROM ?\
        """;

    private final JdbcAggregateOperations template;
    private final JdbcClient jdbcClient;

    @Override
    public List<OfflineTradeItem> insert(List<OfflineTradeItem> rows) {
        return Streamable.of(template.insertAll(rows)).toList();
    }

    @Override
    public List<OfflineTradeItem> update(List<OfflineTradeItem> rows) {
        for (OfflineTradeItem row : rows) {
            final int updated = jdbcClient
                    .sql(UPDATE)
                    .params(
                            row.itemCount(),
                            row.price(),
                            row.sortOrder(),
                            row.id().characterId(),
                            row.id().itemId(),
                            row.id().targetId())
                    .update();
            if (updated == 0) {
                throw new OptimisticLockingFailureException(
                        "character_offline_trade_items has no row %s to update".formatted(row.id()));
            }
        }
        return rows;
    }

    @Override
    public void delete(Collection<OfflineTradeItem> rows) {
        rows.forEach(row -> jdbcClient
                .sql(DELETE)
                .params(row.id().characterId(), row.id().itemId(), row.id().targetId())
                .update());
    }
}
