/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.identity.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class IdentityRepository {
    private final JdbcClient jdbcClient;

    /** Next to the items all other entities with a handle are few. */
    public int countItems() {
        return jdbcClient.sql("SELECT count(*) FROM items").query(Integer.class).single();
    }
}
