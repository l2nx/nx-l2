/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL goes down in the middle of its work and comes back by itself: one of its processes is killed, whereupon it ends every
 * connection and goes through its recovery. The container lives, and so do its port and all that was written. The connection of the
 * test is lost as well, so the test uses one that is opened anew.
 */
final class DatabaseCrash {
    private static final Duration RECOVERY = Duration.ofSeconds(60);

    private final PostgreSQLContainer database;
    private Connection current;

    DatabaseCrash(PostgreSQLContainer database) throws SQLException {
        this.database = database;
        current = database.createConnection("");
    }

    /**
     * By default a commit that nobody waits for is on the disk within 0.6 s, too short to be met by three crashes: now it is up to ten
     * seconds, or until a commit that somebody waits for. What waits for the disk loses nothing either way.
     */
    void keepCommitsInMemory() throws SQLException {
        try (Statement statement = current.createStatement()) {
            statement.execute("ALTER SYSTEM SET wal_writer_delay = '10s'");
            statement.execute("ALTER SYSTEM SET wal_writer_flush_after = '1GB'");
            statement.execute("SELECT pg_reload_conf()");
        }
    }

    /** The same object after each crash. */
    Connection connection() {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, (_, method, arguments) -> {
                    try {
                        return method.invoke(current, arguments);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    /** Returns once the database takes connections again. */
    void crash() throws SQLException, IOException, InterruptedException {
        final int victim;
        try (Statement statement = current.createStatement();
                ResultSet row =
                        statement.executeQuery("SELECT pid FROM pg_stat_activity WHERE backend_type = 'walwriter'")) {
            row.next();
            victim = row.getInt(1);
        }
        final ExecResult killed = database.execInContainer("sh", "-c", "kill -9 " + victim);
        if (killed.getExitCode() != 0) {
            throw new IllegalStateException("The database was not killed: " + killed.getStderr());
        }
        final long start = System.nanoTime();
        // Until it has noticed, the old connection still answers.
        while (isAlive(current)) {
            TimeUnit.MILLISECONDS.sleep(10);
        }
        current.close();
        while (true) {
            try {
                current = database.createConnection("");
                return;
            } catch (SQLException e) {
                if (System.nanoTime() - start > RECOVERY.toNanos()) {
                    throw e;
                }
                TimeUnit.MILLISECONDS.sleep(50);
            }
        }
    }

    private static boolean isAlive(Connection connection) throws SQLException {
        return connection.isValid(5);
    }
}
