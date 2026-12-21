/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.character;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.repository.References;
import app.l2nx.highfive.repository.character.model.BufferScheme;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BufferSchemeRepository {
    private static final String SELECT_ALL = "SELECT character_id, name, skill_ids FROM buffer_schemes";
    // The name compares case-insensitively: a scheme saved under another case replaces the stored one and its name.
    private static final String UPSERT = """
        INSERT INTO buffer_schemes (character_id, name, skill_ids)
        VALUES (?, ?, ?)
        ON CONFLICT (character_id, name) DO UPDATE SET name = EXCLUDED.name, skill_ids = EXCLUDED.skill_ids\
        """;
    private static final String DELETE = "DELETE FROM buffer_schemes WHERE character_id = ? AND name = ?";

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;

    public List<BufferScheme> findAll() {
        return jdbcClient
                .sql(SELECT_ALL)
                .query((rs, rowNum) -> BufferScheme.builder()
                        .characterId(registry.handleOf(rs.getObject("character_id", UUID.class)))
                        .name(rs.getString("name"))
                        .skillIds(skillIds(rs))
                        .build())
                .list();
    }

    public void save(BufferScheme scheme) {
        jdbcClient
                .sql(UPSERT)
                .params(
                        References.required(registry, scheme.characterId()),
                        scheme.name(),
                        scheme.skillIds().toArray(Integer[]::new))
                .update();
    }

    public void delete(BufferScheme scheme) {
        registry.findId(scheme.characterId())
                .ifPresent(
                        id -> jdbcClient.sql(DELETE).params(id, scheme.name()).update());
    }

    private static List<Integer> skillIds(ResultSet rs) throws SQLException {
        final Array array = rs.getArray("skill_ids");
        return List.of((Integer[]) array.getArray());
    }
}
