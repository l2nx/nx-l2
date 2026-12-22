/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;

/**
 * Lets a commit of a dropped part of a stack last longer than the server waits for its answer: the server takes it for
 * failed and goes on, and the database commits it later.
 */
final class LateCommits {
    static final Duration PATIENCE = Duration.ofSeconds(3);

    /** Must end after the retry has started (patience plus first pause) and before the patience of the retry ends. */
    private static final Duration COMMIT = PATIENCE.plusSeconds(3);

    /** Leaves the server time to save what piled up; without it every retry would fail and wait longer and longer. */
    private static final Duration BETWEEN = Duration.ofSeconds(12);

    private LateCommits() {}

    static void install(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            // A sequence, because its value changes at once and for all, not with the transaction.
            statement.execute("""
                CREATE SCHEMA crash_test;
                CREATE SEQUENCE crash_test.next_late_commit;
                CREATE FUNCTION crash_test.wait_at_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                DECLARE
                    moment bigint := extract(epoch FROM clock_timestamp());
                BEGIN
                    IF moment >= (SELECT last_value FROM crash_test.next_late_commit) THEN
                        PERFORM setval('crash_test.next_late_commit', moment + %d);
                        PERFORM pg_sleep(%d);
                    END IF;
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER late_commit AFTER INSERT ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.location = 'VOID')
                    EXECUTE FUNCTION crash_test.wait_at_commit()
                """.formatted(BETWEEN.toSeconds(), COMMIT.toSeconds()));
        }
        stop(connection);
    }

    static void start(Connection connection) throws SQLException {
        nextAt(connection, 1);
    }

    static void stop(Connection connection) throws SQLException {
        nextAt(connection, Long.MAX_VALUE);
    }

    private static void nextAt(Connection connection, long epochSecond) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT setval('crash_test.next_late_commit', " + epochSecond + ")");
        }
    }
}
