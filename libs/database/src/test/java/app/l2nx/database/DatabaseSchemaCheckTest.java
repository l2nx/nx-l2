/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.database;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.postgresql.Driver;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.datasource.SimpleDriverDataSource;

class DatabaseSchemaCheckTest {
    private static final DataSource OWNER = PostgresDatabase.createSchema("schema_check_owner");
    private static final DataSource STRANGER = PostgresDatabase.createSchema("schema_check_stranger");

    private static DataSource ownerWith(String password) {
        return new SimpleDriverDataSource(
                new Driver(), PostgresDatabase.container().getJdbcUrl(), "schema_check_owner", password);
    }

    @Nested
    class Check {
        @Test
        void check_shouldPass_whenRoleOwnsSchema() {
            assertThatCode(() -> new DatabaseSchemaCheck("schema_check_owner").check(OWNER))
                    .doesNotThrowAnyException();
        }

        @Test
        void check_shouldNameSchemaAndRole_whenSchemaMissing() {
            assertThatThrownBy(() -> new DatabaseSchemaCheck("schema_check_missing").check(OWNER))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("CREATE SCHEMA schema_check_missing AUTHORIZATION schema_check_owner");
        }

        @Test
        void check_shouldFail_whenRoleCannotCreateInSchema() {
            assertThatThrownBy(() -> new DatabaseSchemaCheck("schema_check_owner").check(STRANGER))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ALTER SCHEMA schema_check_owner OWNER TO schema_check_stranger");
        }

        @ParameterizedTest
        @NullAndEmptySource
        void check_shouldNameTheSetting_whenThereIsNoPassword(String password) {
            assertThatThrownBy(() -> new DatabaseSchemaCheck("schema_check_owner").check(ownerWith(password)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("spring.datasource.password")
                    .hasMessageContaining("SPRING_DATASOURCE_PASSWORD");
        }

        @Test
        void check_shouldLeaveTheAnswerOfTheDatabase_whenThePasswordIsWrong() {
            assertThatThrownBy(() -> new DatabaseSchemaCheck("schema_check_owner").check(ownerWith("wrong")))
                    .isInstanceOf(CannotGetJdbcConnectionException.class);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"Game", "game-1", "1game", "game;drop", ""})
        void check_shouldRejectName_whenNotAPlainIdentifier(String schema) {
            assertThatThrownBy(() -> new DatabaseSchemaCheck(schema).check(OWNER))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("l2nx.database.schema");
        }
    }
}
