/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.database.PostgresDatabase;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class EarlierWritesTest {
    private static final HikariDataSource DATA_SOURCE = PostgresDatabase.createSchema(
            "earlier_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
    private static final JdbcTemplate JDBC = new JdbcTemplate(DATA_SOURCE);

    @AfterAll
    static void close() {
        DATA_SOURCE.close();
    }

    @Nested
    class AfterPropertiesSet {
        @Test
        void afterPropertiesSet_shouldWaitUntilTheOpenTransactionEnds() throws Exception {
            JDBC.execute("CREATE TABLE rows (id int PRIMARY KEY)");
            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
                    Connection earlier = DATA_SOURCE.getConnection()) {
                earlier.setAutoCommit(false);
                earlier.createStatement().execute("INSERT INTO rows VALUES (1)");

                final Future<Integer> started = executor.submit(() -> {
                    new EarlierWrites(JDBC).afterPropertiesSet();
                    return JDBC.queryForObject("SELECT count(*) FROM rows", Integer.class);
                });

                assertThatThrownBy(() -> started.get(500, TimeUnit.MILLISECONDS))
                        .isInstanceOf(TimeoutException.class);
                earlier.commit();
                assertThat(started.get(10, TimeUnit.SECONDS)).isOne();
            }
        }
    }
}
