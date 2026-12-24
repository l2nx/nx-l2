/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Lets a commit of a dropped part of a stack last longer than the server waits for its answer: the server takes it for
 * failed and goes on, and the database commits it later.
 */
final class LateCommits {
    static final Duration PATIENCE = Duration.ofSeconds(3);

    /** Must end after the retry has started (patience plus first pause) and before the patience of the retry ends. */
    static final Duration COMMIT = PATIENCE.plusSeconds(3);

    /**
     * The server has waited for the commit and asked three times for the outcome, after pauses of one and two seconds,
     * without an answer. It waits four seconds before it asks again: what happens in them, the server does while it does
     * not know that the mail was sent. The first second and a half is for a server that is behind that plan.
     */
    private static final Duration MAIL_COMMIT =
            PATIENCE.multipliedBy(4).plusSeconds(1 + 2).plusMillis(1_500);

    /**
     * The first save of an exchange loses its answer, and two more wait for its rows in vain, each after a pause of the
     * server, of one second and of two. The next save starts after four more seconds; this commit is through two seconds
     * before that.
     */
    static final Duration EXCHANGE_COMMIT =
            PATIENCE.multipliedBy(3).plusSeconds(1 + 2).plusSeconds(2);

    /** Longer than the next server takes to start. */
    private static final Duration OPEN_COMMIT = Duration.ofSeconds(40);

    /**
     * From one late commit to the next, whatever they store, but for the first of each kind. It leaves the server time to
     * save what piled up; without it every retry would fail.
     */
    private static final Duration BETWEEN = Duration.ofSeconds(12);

    /** From one late commit of a kind to the next of that kind: all five kinds have their turn. */
    private static final Duration BETWEEN_TWO_OF_A_KIND = BETWEEN.multipliedBy(5);

    private LateCommits() {}

    static void install(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            // A sequence, because its value changes at once and for all, not with the transaction.
            statement.execute("""
                CREATE SCHEMA crash_test;
                CREATE SEQUENCE crash_test.next_late;
                CREATE SEQUENCE crash_test.next_late_drop;
                CREATE SEQUENCE crash_test.next_late_value_transaction;
                CREATE SEQUENCE crash_test.next_late_craft;
                CREATE SEQUENCE crash_test.next_late_npc_exchange;
                CREATE SEQUENCE crash_test.next_late_lesson;
                CREATE FUNCTION crash_test.wait_at_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                DECLARE
                    moment bigint := extract(epoch FROM clock_timestamp());
                    due regclass := TG_ARGV[0];
                BEGIN
                    -- The first of a kind waits for no other: a rare one might not come again in the round.
                    IF pg_sequence_last_value(due) = 1
                            OR (moment >= pg_sequence_last_value(due)
                                AND moment >= pg_sequence_last_value('crash_test.next_late')) THEN
                        PERFORM setval('crash_test.next_late', moment + %1$d);
                        PERFORM setval(due, moment + %8$d);
                        PERFORM pg_sleep(%2$d);
                    END IF;
                    RETURN NULL;
                END
                $$;
                -- Asks for the lock again and again: a save gives up a lock it waits for after five seconds.
                CREATE FUNCTION crash_test.wait_for_the_test() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    WHILE NOT pg_try_advisory_xact_lock_shared(TG_ARGV[0]::integer) LOOP
                        PERFORM pg_sleep(0.05);
                    END LOOP;
                    RETURN NULL;
                END
                $$;
                CREATE TABLE crash_test.returning_trader (character_id uuid);
                CREATE SEQUENCE crash_test.late_sales MINVALUE 0;
                SELECT setval('crash_test.late_sales', 0);
                CREATE FUNCTION crash_test.wait_at_sale() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF (SELECT last_value FROM crash_test.late_sales) = 0
                            AND EXISTS (SELECT FROM crash_test.returning_trader WHERE character_id = OLD.owner_id) THEN
                        PERFORM setval('crash_test.late_sales', 1);
                        PERFORM pg_sleep(%2$d);
                    END IF;
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER late_sale AFTER UPDATE ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    WHEN (OLD.location = 'INVENTORY' AND OLD.item_template_id <> %3$d)
                    EXECUTE FUNCTION crash_test.wait_at_sale();
                CREATE TABLE crash_test.late_sender (character_id uuid);
                CREATE SEQUENCE crash_test.late_mails MINVALUE 0;
                SELECT setval('crash_test.late_mails', 0);
                CREATE FUNCTION crash_test.wait_at_mail() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF (SELECT last_value FROM crash_test.late_mails) = 0
                            AND EXISTS (SELECT FROM crash_test.late_sender WHERE character_id = NEW.sender_id) THEN
                        PERFORM setval('crash_test.late_mails', 1);
                        PERFORM pg_sleep(%4$s);
                    END IF;
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER late_mail AFTER INSERT ON game.mails
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    EXECUTE FUNCTION crash_test.wait_at_mail();
                CREATE TABLE crash_test.late_exchanger (character_id uuid);
                CREATE SEQUENCE crash_test.late_exchanges MINVALUE 0;
                SELECT setval('crash_test.late_exchanges', 0);
                CREATE FUNCTION crash_test.wait_at_exchange() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF (SELECT last_value FROM crash_test.late_exchanges) = 0
                            AND EXISTS (SELECT FROM crash_test.late_exchanger
                                WHERE character_id IN (OLD.owner_id, NEW.owner_id)) THEN
                        PERFORM setval('crash_test.late_exchanges', 1);
                        PERFORM pg_sleep(%5$d);
                    END IF;
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER late_exchange AFTER UPDATE ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    WHEN (OLD.location = 'INVENTORY' AND NEW.location = 'INVENTORY' AND OLD.owner_id <> NEW.owner_id)
                    EXECUTE FUNCTION crash_test.wait_at_exchange();
                CREATE CONSTRAINT TRIGGER late_commit AFTER INSERT ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.location = 'VOID')
                    EXECUTE FUNCTION crash_test.wait_at_commit('crash_test.next_late_drop');
                CREATE CONSTRAINT TRIGGER late_commit AFTER INSERT ON game.value_transactions
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    EXECUTE FUNCTION crash_test.wait_at_commit('crash_test.next_late_value_transaction');
                CREATE CONSTRAINT TRIGGER late_craft AFTER UPDATE OR DELETE ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (OLD.item_template_id = %6$d)
                    EXECUTE FUNCTION crash_test.wait_at_commit('crash_test.next_late_craft');
                CREATE CONSTRAINT TRIGGER late_npc_exchange AFTER UPDATE OR DELETE ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (OLD.item_template_id = %7$d)
                    EXECUTE FUNCTION crash_test.wait_at_commit('crash_test.next_late_npc_exchange');
                CREATE CONSTRAINT TRIGGER late_lesson AFTER INSERT OR UPDATE ON game.character_skills
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    EXECUTE FUNCTION crash_test.wait_at_commit('crash_test.next_late_lesson');
                CREATE CONSTRAINT TRIGGER late_lesson AFTER INSERT OR UPDATE ON game.clan_skills
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                    EXECUTE FUNCTION crash_test.wait_at_commit('crash_test.next_late_lesson');
                CREATE TABLE crash_test.late_reader (character_id uuid);
                CREATE SEQUENCE crash_test.late_books MINVALUE 0;
                SELECT setval('crash_test.late_books', 0);
                CREATE FUNCTION crash_test.wait_at_book() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF (SELECT last_value FROM crash_test.late_books) = 0
                            AND EXISTS (SELECT FROM crash_test.late_reader WHERE character_id = OLD.owner_id) THEN
                        PERFORM setval('crash_test.late_books', 1);
                        PERFORM pg_sleep(%5$d);
                    END IF;
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER late_book AFTER DELETE ON game.items
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION crash_test.wait_at_book()
                """.formatted(
                            BETWEEN.toSeconds(),
                            COMMIT.toSeconds(),
                            SeededItems.ADENA,
                            BigDecimal.valueOf(MAIL_COMMIT.toMillis(), 3),
                            EXCHANGE_COMMIT.toSeconds(),
                            SeededItems.ARROWS.counter(),
                            SeededItems.SCROLL.counter(),
                            BETWEEN_TWO_OF_A_KIND.toSeconds()));
        }
        stop(connection);
    }

    static void start(Connection connection) throws SQLException {
        nextAt(connection, 1);
    }

    /** What was not late yet since {@link #start}. */
    static List<String> neverLate(Connection connection) throws SQLException {
        final List<String> never = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT 'a drop' FROM crash_test.next_late_drop WHERE last_value = 1
                    UNION ALL SELECT 'a value transaction' FROM crash_test.next_late_value_transaction WHERE last_value = 1
                    UNION ALL SELECT 'a craft' FROM crash_test.next_late_craft WHERE last_value = 1
                    UNION ALL SELECT 'an exchange with an NPC' FROM crash_test.next_late_npc_exchange WHERE last_value = 1
                    UNION ALL SELECT 'a lesson' FROM crash_test.next_late_lesson WHERE last_value = 1
                    """)) {
            while (row.next()) {
                never.add(row.getString(1));
            }
        }
        return never;
    }

    /** Lessons are late from now on, which {@link #start} leaves to the lesson of {@link #delayBookOf}. */
    static void startLessons(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT setval('crash_test.next_late_lesson', 1)");
        }
    }

    /** The next commit in which this character uses up the last piece of something is late, once. */
    static void delayBookOf(Connection connection, String character) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO crash_test.late_reader SELECT id FROM game.characters WHERE name = ?
            """)) {
            statement.setString(1, character);
            statement.executeUpdate();
        }
    }

    static boolean isBookLate(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT last_value FROM crash_test.late_books")) {
            row.next();
            return row.getLong(1) == 1;
        }
    }

    /** The next commit that takes goods from this character is late, once; a payment it gets is none. */
    static void delaySaleOf(Connection connection, String character) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO crash_test.returning_trader SELECT id FROM game.characters WHERE name = ?
            """)) {
            statement.setString(1, character);
            statement.executeUpdate();
        }
    }

    /** The next commit in which this character gives or gets an item of its own row is late, once. */
    static void delayExchangeOf(Connection connection, String character) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO crash_test.late_exchanger SELECT id FROM game.characters WHERE name = ?
            """)) {
            statement.setString(1, character);
            statement.executeUpdate();
        }
    }

    /** Whether a save tried again waits for the end of the late one. */
    static boolean isSaveWaiting(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(
                        "SELECT EXISTS (SELECT FROM pg_locks WHERE locktype = 'advisory' AND NOT granted)")) {
            row.next();
            return row.getBoolean(1);
        }
    }

    /** Every mail that is sent stays at its commit from now on. */
    static void holdMails(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE FUNCTION crash_test.hold_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    PERFORM pg_sleep(%d);
                    RETURN NULL;
                END
                $$;
                CREATE CONSTRAINT TRIGGER open_mail AFTER INSERT ON game.mails
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION crash_test.hold_commit()
                """.formatted(OPEN_COMMIT.toSeconds()));
        }
    }

    /** Waits for the mails that are held. */
    static void holdNoMails(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP FUNCTION crash_test.hold_commit() CASCADE");
        }
    }

    /** From now on a save that meets a trigger with {@code crash_test.wait_for_the_test(lock)} waits at its commit. */
    static void hold(Connection connection, int lock) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT pg_advisory_lock(" + lock + ")");
        }
    }

    static void letGo(Connection connection, int lock) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("SELECT pg_advisory_unlock(" + lock + ")");
        }
    }

    /** How many commits of a game server, maybe a dead one, the database still works on. */
    /** After the kill of the server: what waits at its commit is lost with it, as if it had never been sent. */
    static void loseHeldCommits(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                SELECT pg_terminate_backend(pid) FROM pg_stat_activity
                WHERE application_name = 'game' AND wait_event = 'PgSleep'
                """);
        }
    }

    static int heldCommits(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT count(*) FROM pg_stat_activity WHERE application_name = 'game' AND wait_event = 'PgSleep'
                    """)) {
            row.next();
            return row.getInt(1);
        }
    }

    static boolean isExchangeLate(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT last_value FROM crash_test.late_exchanges")) {
            row.next();
            return row.getLong(1) == 1;
        }
    }

    /** The next mail of this character is committed late, once. */
    static void delayMailOf(Connection connection, String character) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO crash_test.late_sender SELECT id FROM game.characters WHERE name = ?
            """)) {
            statement.setString(1, character);
            statement.executeUpdate();
        }
    }

    static boolean isMailLate(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT last_value FROM crash_test.late_mails")) {
            row.next();
            return row.getLong(1) == 1;
        }
    }

    static boolean isSaleLate(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT last_value FROM crash_test.late_sales")) {
            row.next();
            return row.getLong(1) == 1;
        }
    }

    static void stop(Connection connection) throws SQLException {
        nextAt(connection, Long.MAX_VALUE);
    }

    private static void nextAt(Connection connection, long epochSecond) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                SELECT setval('crash_test.next_late_drop', %1$d),
                    setval('crash_test.next_late_value_transaction', %1$d),
                    setval('crash_test.next_late_craft', %1$d),
                    setval('crash_test.next_late_npc_exchange', %1$d),
                    setval('crash_test.next_late_lesson', %2$d)
                """.formatted(epochSecond, Long.MAX_VALUE));
        }
    }
}
