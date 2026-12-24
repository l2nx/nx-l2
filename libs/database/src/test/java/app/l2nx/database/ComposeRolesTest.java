/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** The database of {@code compose.yaml}, set up by its own script. */
class ComposeRolesTest {
    // The quote would end the literal of a script that puts the password into the statement as it is.
    private static final String PASSWORD = "it's one of my own";

    private static boolean ownsItsSchema(String url, String role, String schema) throws SQLException {
        try (Connection connection = DriverManager.getConnection(url, role, PASSWORD);
                ResultSet owner = connection
                        .createStatement()
                        .executeQuery("SELECT nspowner = current_user::regrole FROM pg_namespace WHERE nspname = '"
                                + schema + "'")) {
            return owner.next() && owner.getBoolean(1);
        }
    }

    @Test
    void roles_shouldOwnTheirSchemas_andTakeThePasswordOfTheEnvironment() throws SQLException {
        try (PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE)
                .withEnv("SPRING_DATASOURCE_PASSWORD", PASSWORD)
                .withCopyFileToContainer(
                        MountableFile.forHostPath("../../docker/postgres-init.sql"),
                        "/docker-entrypoint-initdb.d/nx-l2.sql")) {
            database.start();

            assertThat(ownsItsSchema(database.getJdbcUrl(), "l2nx_login", "login"))
                    .isTrue();
            assertThat(ownsItsSchema(database.getJdbcUrl(), "l2nx_game", "game"))
                    .isTrue();
        }
    }
}
