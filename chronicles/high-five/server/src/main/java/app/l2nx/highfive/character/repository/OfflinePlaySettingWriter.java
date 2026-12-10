/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.highfive.repository.offline.model.CharacterOfflinePlaySetting;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.util.Streamable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Deletes by the natural key with the null semantics of its unique constraint: a delete by id of the template would
 * compare {@code target_id = NULL} and miss the row of a flag entry.
 */
@Repository
@RequiredArgsConstructor
public class OfflinePlaySettingWriter implements PartWriter<CharacterOfflinePlaySetting> {
    private static final String DELETE = """
        DELETE FROM character_offline_play_settings
        WHERE character_id = ? AND entry_type = ? AND target_id IS NOT DISTINCT FROM ?\
        """;

    private final JdbcAggregateOperations template;
    private final JdbcClient jdbcClient;

    @Override
    public List<CharacterOfflinePlaySetting> insert(List<CharacterOfflinePlaySetting> rows) {
        return Streamable.of(template.insertAll(rows)).toList();
    }

    @Override
    public List<CharacterOfflinePlaySetting> update(List<CharacterOfflinePlaySetting> rows) {
        throw new UnsupportedOperationException("Rows of character_offline_play_settings hold only their key");
    }

    @Override
    public void delete(Collection<CharacterOfflinePlaySetting> rows) {
        rows.forEach(row -> jdbcClient
                .sql(DELETE)
                .params(
                        row.id().characterId(),
                        row.id().entryType().name(),
                        row.id().targetId())
                .update());
    }
}
