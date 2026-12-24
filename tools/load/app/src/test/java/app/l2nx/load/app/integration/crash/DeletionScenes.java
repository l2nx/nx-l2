/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Two characters are deleted by their players. The server does it in two steps, first their mail and then their rows: one is
 * deleted whole, and the server is killed between the steps of the other.
 */
@RequiredArgsConstructor
final class DeletionScenes {
    private static final String WHOLE = "crashdoomeda";
    private static final String HALF = "crashdoomedb";
    static final List<String> DOOMED = List.of(WHOLE, HALF);

    /** Sends them something, and gets something. Never in the game. */
    private static final String FRIEND = "crashpenpal";

    static final List<String> NAMES = List.of(WHOLE, HALF, FRIEND);

    private static final int PIECES = 7;
    private static final int PAYMENT = 1_000;

    private final EventLoop loop;
    private final Connection connection;
    /** Holds the row of the one that is not to go yet. */
    private final Connection holding;

    /** Without days to think it over: the server deletes at once, and whom it did not get to when the list is shown next. */
    static void configure(LocalServers servers) throws IOException {
        servers.configureGame("Player.ini", Map.of("DeleteCharAfterDays", "0"));
    }

    /** No server is running. */
    void store() throws SQLException {
        execute(
                "DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name IN ('%s')"
                        .formatted(String.join("', '", NAMES)));
        for (String name : DOOMED) {
            execute("""
                INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location, location_slot,
                    custom_type1, custom_type2)
                SELECT uuidv7(), c.id, i.template_id, %d, 0, i.location, i.slot, 0, 0 FROM game.characters c,
                    (VALUES (%d, 'INVENTORY', 0), (%d, 'WAREHOUSE', NULL), (%d, 'FREIGHT', NULL))
                        AS i (template_id, location, slot)
                WHERE c.name = '%s'
                """.formatted(
                    PIECES, DeletionLaws.OWNED.get(0), DeletionLaws.OWNED.get(1), DeletionLaws.OWNED.get(2), name));
            send(FRIEND, name, DeletionLaws.GIFT, "NULL");
            send(name, FRIEND, DeletionLaws.PARCEL, String.valueOf(PAYMENT));
        }
    }

    private void send(String sender, String receiver, int templateId, String payment) throws SQLException {
        execute("""
            WITH mail AS (
                INSERT INTO game.mails (id, type, sender_id, sender_name, receiver_id, receiver_name, subject, cod_adena,
                    attachments, sent_at, expires_at)
                SELECT uuidv7(), 'PLAYER', s.id, s.name, r.id, r.name, 'crash', %s, 'ATTACHED', now(),
                    now() + interval '10 days'
                FROM game.characters s, game.characters r WHERE s.name = '%s' AND r.name = '%s'
                RETURNING id)
            INSERT INTO game.items (id, item_template_id, count, enchant_level, location, mail_id, custom_type1,
                custom_type2)
            SELECT uuidv7(), %d, %d, 0, 'MAIL', id, 0, 0 FROM mail
            """.formatted(payment, sender, receiver, templateId, PIECES));
    }

    /** One is gone, and of the other only the mail is settled: until its row waits. */
    void play(P267Protocol protocol) throws Exception {
        holding.setAutoCommit(false);
        try (Statement statement = holding.createStatement()) {
            // Whoever writes to the row or refers to it may go on; only a deletion has to wait.
            statement.execute("SELECT id FROM game.characters WHERE name = '%s' FOR KEY SHARE".formatted(HALF));
        }
        for (String name : DOOMED) {
            final DoomedClient client = new DoomedClient(loop, name);
            client.showList(protocol);
            client.deleteTheFirst();
        }
        CrashRunTest.await(WHOLE + " is deleted", () -> isGone(WHOLE));
        CrashRunTest.await("the mail of " + HALF + " is settled", () -> isMailSettled(HALF));
        CrashRunTest.await("the deletion of " + HALF + " waits for its row", () -> count("""
                SELECT count(*) FROM pg_stat_activity WHERE application_name = 'game' AND wait_event_type = 'Lock'
                """) == 1);
        assertThat(isMailSettled(WHOLE))
                .as("the mail of " + WHOLE + " is settled")
                .isTrue();
    }

    /** The server is killed: what waited for the row gets it, and has nobody left to commit it. */
    void letGo() throws SQLException {
        holding.rollback();
    }

    void assertHalfDone() throws SQLException {
        assertThat(isGone(HALF)).as(HALF + " is deleted").isFalse();
        assertThat(count("""
                SELECT count(*) FROM game.items i JOIN game.characters c ON c.id = i.owner_id WHERE c.name = '%s'
                """.formatted(HALF))).as("what " + HALF + " owns").isEqualTo(DeletionLaws.OWNED.size());
    }

    /** By the next server, as soon as it shows the list. */
    void playTheRest(P267Protocol protocol) throws Exception {
        final DoomedClient client = new DoomedClient(loop, HALF);
        client.showList(protocol);
        CrashRunTest.await(HALF + " is deleted", () -> isGone(HALF));
        assertThat(isMailSettled(HALF))
                .as("the mail of " + HALF + " is settled")
                .isTrue();
        assertThat(count("SELECT count(*) FROM game.items WHERE item_template_id IN (%d, %d, %d)"
                        .formatted(DeletionLaws.OWNED.toArray())))
                .as("what the two owned")
                .isZero();
    }

    private boolean isGone(String name) throws SQLException {
        return count("SELECT count(*) FROM game.characters WHERE name = '%s'".formatted(name)) == 0;
    }

    /** What it was sent is on its way back, once, and what it has sent waits for no payment any more. */
    private boolean isMailSettled(String name) throws SQLException {
        return count("""
                SELECT count(*) FROM game.mails m JOIN game.mails first ON first.id = m.returned_from_id
                JOIN game.items i ON i.mail_id = m.id
                WHERE first.receiver_name = '%s' AND m.receiver_name = '%s' AND i.item_template_id = %d AND i.count = %d
                """.formatted(name, FRIEND, DeletionLaws.GIFT, PIECES)) == 1
                && count("""
                SELECT count(*) FROM game.mails m JOIN game.items i ON i.mail_id = m.id
                WHERE m.sender_name = '%s' AND m.receiver_name = '%s' AND m.cod_adena IS NULL
                    AND i.item_template_id = %d AND i.count = %d
                """.formatted(name, FRIEND, DeletionLaws.PARCEL, PIECES)) == 1;
    }

    private long count(String query) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query)) {
            row.next();
            return row.getLong(1);
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
