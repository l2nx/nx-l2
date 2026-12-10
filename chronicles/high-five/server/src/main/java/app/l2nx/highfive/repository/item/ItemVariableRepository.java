/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item;

import app.l2nx.engine.core.identity.IdentityRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Named text variables of an item. The item row must exist first.
 */
@Repository
@RequiredArgsConstructor
public class ItemVariableRepository {
    private static final String SELECT_VARIABLES =
            "SELECT name, content FROM item_variables WHERE item_id = ? ORDER BY name";

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;

    public Map<String, String> findAll(int objectId) {
        final Map<String, String> variables = new LinkedHashMap<>();
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient.sql(SELECT_VARIABLES).param(id).query((RowCallbackHandler)
                        rs -> variables.put(rs.getString("name"), rs.getString("content"))));
        return variables;
    }
}
