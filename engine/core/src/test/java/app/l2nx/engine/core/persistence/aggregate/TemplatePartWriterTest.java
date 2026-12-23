/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import lombok.Builder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.jdbc.core.JdbcTemplate;

class TemplatePartWriterTest {
    private static final DataSource DATA_SOURCE = withTable();
    private static final JdbcTemplate JDBC = new JdbcTemplate(DATA_SOURCE);

    private final TemplatePartWriter<SlotRow> writer =
            new TemplatePartWriter<>(SpringDataJdbc.over(DATA_SOURCE).template());
    private final UUID ownerId = EntityIds.next();

    @Builder(toBuilder = true)
    record SlotKey(UUID ownerId, int slot) {}

    @Table("slot_rows")
    @Builder(toBuilder = true)
    record SlotRow(@Id @Embedded.Nullable SlotKey id, int amount) {}

    private static DataSource withTable() {
        final DataSource dataSource = PostgresDatabase.createSchema(
                "template_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        new JdbcTemplate(dataSource).execute("""
            CREATE TABLE slot_rows (
                owner_id uuid NOT NULL,
                slot integer NOT NULL,
                amount integer NOT NULL,
                PRIMARY KEY (owner_id, slot))
            """);
        return dataSource;
    }

    private SlotRow row(int slot, int amount) {
        return new SlotRow(new SlotKey(ownerId, slot), amount);
    }

    private List<Integer> amounts() {
        return JDBC.queryForList(
                "SELECT amount FROM slot_rows WHERE owner_id = ? ORDER BY slot", Integer.class, ownerId);
    }

    @Nested
    class Insert {
        @Test
        void insert_shouldWriteNewRows_byTheirCompositeKey() {
            writer.insert(List.of(row(1, 10), row(2, 20)));

            assertThat(amounts()).containsExactly(10, 20);
        }
    }

    @Nested
    class Update {
        @Test
        void update_shouldRewriteTheRowsOfTheirKeys() {
            writer.insert(List.of(row(1, 10), row(2, 20)));

            writer.update(List.of(row(2, 25)));

            assertThat(amounts()).containsExactly(10, 25);
        }

        @Test
        void update_shouldFailAndNameTheRow_whenItIsNoLongerThere() {
            writer.insert(List.of(row(1, 10)));

            assertThatThrownBy(() -> writer.update(List.of(row(1, 15), row(2, 25))))
                    .isInstanceOf(OptimisticLockingFailureException.class)
                    .hasMessageContainingAll("slot_rows", ownerId.toString(), "slot=2");
        }
    }

    @Nested
    class Delete {
        @Test
        void delete_shouldRemoveTheRowsOfTheirKeys() {
            writer.insert(List.of(row(1, 10), row(2, 20)));

            writer.delete(List.of(row(1, 10)));

            assertThat(amounts()).containsExactly(20);
        }
    }
}
