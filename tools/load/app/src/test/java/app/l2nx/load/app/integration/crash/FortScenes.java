/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.client.GameClient;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

/**
 * One siege of a fortress and one war of the flags over four servers. The fortress is won, and the war runs out of time; each
 * server is killed during the commit of such an end.
 */
@RequiredArgsConstructor
final class FortScenes {
    static final int FORT = 101;
    /** Bandit Stronghold. */
    static final int HALL = 35;

    /** Its clan attacks the fortress. */
    static final String RAIDER = "crashraidfort";

    private static final String WARDEN = "crashcaptain";
    /** Its clan has the hall. */
    private static final String HOLDER = "crashholder";

    private static final String CHALLENGER = "crashflaga";
    /** Out of the war before the first kill. */
    private static final String LOSER = "crashflagb";

    static final List<String> NAMES = List.of(RAIDER, WARDEN, HOLDER, CHALLENGER, LOSER);

    /** Where a headquarters may stand, with the outer gate in sight. */
    private static final String PLACE = "x = -55500, y = 157200, z = -2050";

    private static final int GATE = 18_220_008;
    private static final int FIRST_FLAG = 35_423;
    private static final int CLAN_LEVEL = 5;
    private static final int NEAR = 200;
    private static final long GEMSTONES = 10L * SiegeClient.GEMSTONES;

    /** Of an hour; with 20 minutes or less a war does not go on after a restart. */
    private static final int MINUTES_OF_THE_WAR = 45;

    /** The advisory locks the test holds while the end of the siege or of the war has to wait at its commit. */
    private static final int HELD_SIEGE = 32_326;

    private static final int HELD_WAR = 32_327;

    private static final Pattern OPENED = Pattern.compile("Siege of \\w+ fort opened");
    private static final Duration OPENING_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /** Longer than two save windows. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    private final EventLoop loop;
    private final Connection connection;
    private GameMaster warden;
    private SiegeClient raider;

    /** No server is running. */
    void store() throws SQLException {
        for (String leader : List.of(RAIDER, HOLDER, CHALLENGER, LOSER)) {
            execute("""
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), '%1$sclan', %2$d, id FROM game.characters WHERE name = '%1$s'
                    RETURNING id)
                UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s'
                """.formatted(leader, CLAN_LEVEL));
        }
        execute("DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name = '%s'"
                .formatted(RAIDER));
        SeededItems.store(connection, RAIDER, Map.of(SiegeClient.GEMSTONE, GEMSTONES));
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET %s WHERE name IN ('%s', '%s')".formatted(PLACE, RAIDER, WARDEN));
        execute("UPDATE game.characters SET access_level = %d WHERE name = '%s'"
                .formatted(GameMaster.ACCESS_LEVEL, WARDEN));
    }

    void install() throws SQLException {
        execute("""
            CREATE CONSTRAINT TRIGGER held_fort_siege_end AFTER DELETE ON game.fort_sieges
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION crash_test.wait_for_the_test('%d');
            CREATE CONSTRAINT TRIGGER held_flag_war_end AFTER UPDATE ON game.siegable_clan_hall_states
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (OLD.siege_began_at IS NOT NULL AND NEW.siege_began_at IS NULL)
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(HELD_SIEGE, HELD_WAR));
    }

    /**
     * No server is running. The raiders are registered, and a game master will call the siege before its hour. The war of the
     * flags is under way already: a server takes ten minutes to begin one.
     */
    void letThemBegin() throws SQLException {
        execute("""
            INSERT INTO game.fort_states (fort_id, siege_at) VALUES (%1$d, now() + interval '1 hour')
            ON CONFLICT (fort_id) DO UPDATE SET siege_at = excluded.siege_at, owner_clan_id = NULL;
            INSERT INTO game.fort_siege_clans (fort_id, clan_id)
            SELECT %1$d, id FROM game.clans WHERE name = '%2$sclan'
            """.formatted(FORT, RAIDER));
        int flag = FIRST_FLAG;
        for (String leader : List.of(CHALLENGER, LOSER)) {
            execute("""
                INSERT INTO game.clan_hall_siege_attackers (clan_hall_id, clan_id)
                SELECT %1$d, id FROM game.clans WHERE name = '%2$sclan';
                INSERT INTO game.siegable_hall_flag_war_attackers (clan_hall_id, clan_id, flag_npc_id)
                SELECT %1$d, id, %3$d FROM game.clans WHERE name = '%2$sclan';
                INSERT INTO game.siegable_hall_flag_war_attacker_members (clan_hall_id, clan_id, character_id)
                SELECT %1$d, id, leader_character_id FROM game.clans WHERE name = '%2$sclan'
                """.formatted(HALL, leader, flag++));
        }
        // Last of all: whoever joins a war under way was out of it.
        execute("""
            INSERT INTO game.siegable_clan_hall_states (clan_hall_id, owner_clan_id, next_siege_at, siege_began_at)
            SELECT %1$d, id, now(), now() FROM game.clans WHERE name = '%2$sclan'
            ON CONFLICT (clan_hall_id) DO UPDATE
            SET owner_clan_id = excluded.owner_clan_id, next_siege_at = excluded.next_siege_at,
                siege_began_at = excluded.siege_began_at
            """.formatted(HALL, HOLDER));
    }

    /** No server is running, and the fortress will be won from the next one. */
    void holdTheEndOfTheSiege() throws SQLException {
        LateCommits.hold(connection, HELD_SIEGE);
    }

    /** No server is running, and the next one ends the war of the flags. */
    void letTheWarEnd() throws SQLException {
        execute(
                "UPDATE game.siegable_clan_hall_states SET siege_began_at = now() - interval '%d minutes' WHERE clan_hall_id = %d"
                        .formatted(MINUTES_OF_THE_WAR, HALL));
        LateCommits.hold(connection, HELD_WAR);
    }

    /** A gate falls, a headquarters stands and one clan is out of the war of the flags when the server is killed. */
    void playTheBeginning(P267Protocol protocol, LocalServers servers) throws Exception {
        enterAsWarden(protocol);
        warden.beginFortSiege(FORT);
        CrashRunTest.await("the siege of the fortress is under way", () -> ofTheFort("fort_sieges") == 1);
        // It is on record before everybody has been sent out.
        servers.awaitGameLog(OPENED, OPENING_TIMEOUT);
        // Whoever is sent out by the siege and recalled before its client has arrived is sent out once more.
        enterAsRaider(protocol);
        CrashRunTest.await("the gate is in sight", () -> warden.sees(GATE));
        assertThat(isBesideTheWarden())
                .as("the raider has entered the game on the battlefield")
                .isFalse();
        warden.recall(RAIDER);
        CrashRunTest.await("the raider is before the fortress", this::isBesideTheWarden);
        raider.build("headquarters", raider::buildHeadquarters, () -> ofTheFort("fort_siege_headquarters") == 1);
        warden.fell(GATE);
        CrashRunTest.await("the ruins are stored", () -> ofTheFort("fort_siege_ruins") == 1);

        CrashRunTest.await("the owner takes part in the war of the flags", () -> flagsOf(HOLDER) == 1);
        warden.sendOutOfTheHallSiege(HALL, LOSER + "clan");
        CrashRunTest.await("the loser is out", () -> flagsOf(LOSER) == 0);
        assertThat(flagsOf(CHALLENGER)).as("flags of the challenger").isOne();
        assertNotBroken();
    }

    /** Both go on, and the raiders win the fortress: until that waits at its commit. */
    void playTheVictory(P267Protocol protocol, LocalServers servers) throws Exception {
        servers.awaitGameLog(OPENED, OPENING_TIMEOUT);
        enter(protocol);
        // Whatever this server has not taken up is gone from the database by then.
        TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
        assertThat(ofTheFort("fort_sieges")).as("sieges after the restart").isOne();
        assertThat(ofTheFort("fort_siege_headquarters"))
                .as("headquarters after the restart")
                .isOne();
        assertThat(ofTheFort("fort_siege_ruins")).as("ruins after the restart").isOne();
        assertThat(isTheWarUnderWay()).as("the war goes on after the restart").isTrue();
        assertThat(flagsOf(CHALLENGER))
                .as("flags of the challenger after the restart")
                .isOne();
        assertThat(flagsOf(LOSER)).as("flags of the loser after the restart").isZero();
        warden.giveFort(FORT, raider.objectId());
        awaitTheHeldEnd();
        assertNotBroken();
    }

    /** The server is killed, and the database still works on the end. */
    void letTheVictoryCommit() throws Exception {
        LateCommits.letGo(connection, HELD_SIEGE);
        CrashRunTest.await("the end of the siege that was open", () -> ofTheFort("fort_sieges") == 0);
        assertThat(isWonByTheRaiders()).as("the raiders have the fortress").isTrue();
    }

    /** The server ends the war as soon as it has started. */
    void awaitTheHeldEnd() throws Exception {
        CrashRunTest.await("the end waits at its commit", () -> LateCommits.heldCommits(connection), held -> held == 1);
        TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
    }

    /** The server is killed, and the database still works on the end. */
    void letTheEndOfTheWarCommit() throws Exception {
        LateCommits.letGo(connection, HELD_WAR);
        CrashRunTest.await("the end of the war that was open", () -> !isTheWarUnderWay());
    }

    /** By the next server. */
    void assertOver() throws SQLException {
        for (String table : List.of("fort_sieges", "fort_siege_clans", "fort_siege_ruins", "fort_siege_headquarters")) {
            assertThat(ofTheFort(table)).as(table).isZero();
        }
        assertThat(isWonByTheRaiders()).as("the raiders have the fortress").isTrue();
        assertThat(isTheWarUnderWay()).as("the war is under way").isFalse();
        for (String table : List.of(
                "clan_hall_siege_attackers",
                "siegable_hall_flag_war_attackers",
                "siegable_hall_flag_war_attacker_members")) {
            assertThat(count("SELECT count(*) FROM game.%s WHERE clan_hall_id = %d".formatted(table, HALL)))
                    .as(table)
                    .isZero();
        }
        assertThat(count("""
                SELECT count(*) FROM game.siegable_clan_hall_states s JOIN game.clans k ON k.id = s.owner_clan_id
                WHERE s.clan_hall_id = %d AND k.name = '%sclan' AND s.next_siege_at > now()
                """.formatted(HALL, HOLDER)))
                .as("the hall is with its owner, and has another date")
                .isOne();
    }

    private void assertNotBroken() throws Exception {
        for (GameClient client : List.of(warden, raider)) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    private void enter(P267Protocol protocol) throws Exception {
        enterAsWarden(protocol);
        enterAsRaider(protocol);
    }

    private void enterAsWarden(P267Protocol protocol) throws Exception {
        warden = new GameMaster(loop, WARDEN);
        warden.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private void enterAsRaider(P267Protocol protocol) throws Exception {
        raider = new SiegeClient(loop, RAIDER);
        raider.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private boolean isBesideTheWarden() {
        final Position here = raider.position();
        final Position there = warden.position();
        return Math.hypot(here.x() - there.x(), here.y() - there.y()) < NEAR;
    }

    private boolean isWonByTheRaiders() throws SQLException {
        return count("""
                SELECT count(*) FROM game.fort_states s JOIN game.clans k ON k.id = s.owner_clan_id
                WHERE s.fort_id = %d AND k.name = '%sclan'
                """.formatted(FORT, RAIDER)) == 1;
    }

    private boolean isTheWarUnderWay() throws SQLException {
        return count(
                        "SELECT count(*) FROM game.siegable_clan_hall_states WHERE siege_began_at IS NOT NULL AND clan_hall_id = "
                                + HALL)
                == 1;
    }

    private long flagsOf(String leader) throws SQLException {
        return count("""
            SELECT count(*) FROM game.siegable_hall_flag_war_attackers a JOIN game.clans k ON k.id = a.clan_id
            WHERE a.clan_hall_id = %d AND k.name = '%sclan'
            """.formatted(HALL, leader));
    }

    /** The rows of the fortress in this table. */
    private long ofTheFort(String table) throws SQLException {
        return count("SELECT count(*) FROM game.%s WHERE fort_id = %d".formatted(table, FORT));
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
