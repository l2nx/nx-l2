/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everything committed since {@link #open}, in commit order: a crash leaves a prefix of it, so a law that holds after
 * every commit holds after every crash. The server needs {@code wal_level = logical}.
 */
final class CommitStream {
    private static final String SLOT = "crash_test";
    private static final String MARK_PREFIX = "crash-test";
    private static final Pattern BEGIN = Pattern.compile("BEGIN (\\d+)");
    private static final Pattern MARK =
            Pattern.compile("message: transactional: 1 prefix: " + MARK_PREFIX + ", sz: \\d+ content:(\\w+)");
    private static final Pattern COMMIT = Pattern.compile("COMMIT \\d+ \\(at (.+)\\)");
    private static final int FETCH_SIZE = 1_000;

    private final Path file;
    /** Of the last commit in the file: a slot is stored at a checkpoint only, so a crash makes it hand out the later ones again. */
    private long lastCommit;

    CommitStream(Path file) {
        this.file = file;
    }

    void open(Connection connection) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT pg_create_logical_replication_slot(?, 'test_decoding')")) {
            statement.setString(1, SLOT);
            statement.execute();
        }
    }

    /** Transactional: the mark is part of the connection's current transaction. */
    static void mark(Connection connection, StreamMark mark) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT pg_logical_emit_message(true, ?, ?)")) {
            statement.setString(1, MARK_PREFIX);
            statement.setString(2, mark.name());
            statement.execute();
        }
    }

    void drain(Connection connection) throws SQLException, IOException {
        // The driver reads row by row only inside a transaction.
        connection.setAutoCommit(false);
        try (BufferedWriter writer =
                        Files.newBufferedWriter(file, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                PreparedStatement statement = connection.prepareStatement("""
                    SELECT lsn - '0/0' AS place, data FROM pg_logical_slot_get_changes(?, NULL, NULL, 'skip-empty-xacts', 'on',
                        'include-timestamp', 'on')
                    """)) {
            statement.setString(1, SLOT);
            statement.setFetchSize(FETCH_SIZE);
            try (ResultSet rows = statement.executeQuery()) {
                final List<String> transaction = new ArrayList<>();
                while (rows.next()) {
                    // A line break of a text column, such as the body of a mail, would end the line of the file.
                    final String line =
                            rows.getString("data").replace('\n', ' ').replace('\r', ' ');
                    transaction.add(line);
                    if (COMMIT.matcher(line).matches()) {
                        final long place = rows.getLong("place");
                        if (place > lastCommit) {
                            lastCommit = place;
                            for (String one : transaction) {
                                writer.write(one);
                                writer.newLine();
                            }
                        }
                        transaction.clear();
                    }
                }
            }
        }
        connection.setAutoCommit(true);
    }

    void forEach(Consumer<Commit> reader) throws IOException {
        try (BufferedReader lines = Files.newBufferedReader(file)) {
            int number = 0;
            long transactionId = 0;
            final List<RowChange> changes = new ArrayList<>();
            final List<StreamMark> marks = new ArrayList<>();
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                final Matcher begin = BEGIN.matcher(line);
                final Matcher mark = MARK.matcher(line);
                final Matcher commit = COMMIT.matcher(line);
                if (begin.matches()) {
                    transactionId = Long.parseLong(begin.group(1));
                } else if (line.startsWith("table ")) {
                    changes.add(RowChange.parse(line));
                } else if (mark.matches()) {
                    marks.add(StreamMark.valueOf(mark.group(1)));
                } else if (commit.matches()) {
                    number++;
                    reader.accept(Commit.builder()
                            .number(number)
                            .transactionId(transactionId)
                            .at(DatabaseTime.parse(commit.group(1)))
                            .changes(changes)
                            .marks(marks)
                            .build());
                    changes.clear();
                    marks.clear();
                } else {
                    throw new IllegalStateException("Not a line of the commit stream: " + line);
                }
            }
        }
    }
}
