/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence;

import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Holds the start until the database has ended the transactions a killed run left behind: a commit it is still working on
 * would otherwise change rows this run has already loaded.
 */
@Slf4j
@RequiredArgsConstructor
public final class EarlierWrites implements InitializingBean {
    private static final long POLL_MILLIS = 200;
    // Idle ones count: a dead process's COMMIT may be on its way. idle_in_transaction_session_timeout ends the rest.
    private static final String RUNNING = """
        SELECT pid || ':' || backend_xid
        FROM pg_stat_activity
        WHERE datname = current_database()
          AND usename = current_user
          AND backend_xid IS NOT NULL
        """;

    private final JdbcTemplate jdbc;

    @Override
    public void afterPropertiesSet() throws InterruptedException {
        final Set<String> left = running();
        if (left.isEmpty()) {
            return;
        }

        log.warn("Waiting for {} transactions of an earlier run to end: {}", left.size(), left);
        final long start = System.nanoTime();
        while (!left.isEmpty()) {
            Thread.sleep(POLL_MILLIS);
            left.retainAll(running());
        }
        log.warn(
                "The transactions of an earlier run ended after {} s",
                TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start));
    }

    private Set<String> running() {
        return new TreeSet<>(jdbc.queryForList(RUNNING, String.class));
    }
}
