/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.PostgresDatabase;
import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.RowChange.Kind;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.postgresql.PostgreSQLContainer;

class CommitStreamTest {
    @TempDir
    private Path directory;

    @Test
    void forEach_shouldGiveEveryCommitInOrder_overSeveralDrains() throws Exception {
        final CommitStream stream = new CommitStream(directory.resolve("commits.txt"));
        final List<Commit> actual = new ArrayList<>();
        // The clock of the container may be a little off.
        final Instant begun = Instant.now().minusSeconds(60);
        try (PostgreSQLContainer database = new PostgreSQLContainer(PostgresDatabase.IMAGE)
                .withCommand("postgres", "-c", "fsync=off", "-c", "wal_level=logical")) {
            database.start();
            try (Connection connection = database.createConnection("");
                    Connection late = database.createConnection("")) {
                commitEveryKind(stream, connection, late);
            }
        }

        stream.forEach(actual::add);

        assertThat(actual).extracting(Commit::number).containsExactly(1, 2, 3, 4);
        assertThat(actual)
                .extracting(Commit::at)
                .isSorted()
                .allSatisfy(at -> assertThat(at).isBetween(begun, Instant.now().plusSeconds(60)));
        assertThat(actual.get(0).marks()).containsExactly(StreamMark.SEEDED);
        assertThat(actual.get(0).changes()).singleElement().satisfies(change -> {
            assertThat(change.table()).isEqualTo("game.items");
            assertThat(change.kind()).isEqualTo(Kind.UPDATE);
            assertThat(change.columns())
                    .containsEntry("id", "00000000-0000-0000-0000-000000000001")
                    .containsEntry("owner_id", null)
                    .containsEntry("note", "it's [x]:'y'  COMMIT 1")
                    .containsEntry("ratio", "0.5")
                    .containsEntry("tags", "{}");
        });
        assertThat(actual.get(1).changes())
                .singleElement()
                .satisfies(change -> assertThat(change.kind()).isEqualTo(Kind.INSERT));
        assertThat(actual.get(2).changes())
                .containsExactly(RowChange.builder()
                        .table("game.items")
                        .kind(Kind.DELETE)
                        .columns(Map.of("id", "00000000-0000-0000-0000-000000000002"))
                        .build());
        assertThat(actual.get(3).changes()).isEmpty();
        assertThat(actual.get(3).marks()).containsExactly(StreamMark.STARTING);
    }

    private static void commitEveryKind(CommitStream stream, Connection connection, Connection late)
            throws SQLException, IOException {
        execute(connection, "CREATE SCHEMA game");
        execute(connection, """
            CREATE TABLE game.items (id uuid PRIMARY KEY, owner_id uuid, note text, ratio double precision, tags uuid[])
            """);
        execute(connection, """
            INSERT INTO game.items (id) VALUES ('00000000-0000-0000-0000-000000000001')
            """);
        stream.open(connection);

        late.setAutoCommit(false);
        execute(late, "INSERT INTO game.items (id) VALUES ('00000000-0000-0000-0000-000000000002')");
        connection.setAutoCommit(false);
        execute(connection, """
            UPDATE game.items SET note = 'it''s [x]:''y'' ' || chr(10) || 'COMMIT 1', tags = '{}',
                ratio = 0.5
            """);
        CommitStream.mark(connection, StreamMark.SEEDED);
        connection.commit();
        connection.setAutoCommit(true);
        stream.drain(connection);
        late.commit();
        execute(connection, "DELETE FROM game.items WHERE note IS NULL");
        CommitStream.mark(connection, StreamMark.STARTING);
        stream.drain(connection);
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
