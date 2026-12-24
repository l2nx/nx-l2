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
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;

/**
 * One siege over four servers: what has fallen before the first kill, the castle in other hands before the second one, and the
 * end, which commits after the third one. Its times are moved in the database while no server runs, so it lasts as long as
 * always.
 */
@RequiredArgsConstructor
final class SiegeScenes {
    /** Its clan has the castle. */
    static final String KEEPER = "crashkeeper";

    private static final String MARSHAL = "crashmarshal";
    static final List<String> NAMES = List.of(SiegeClient.NAME, KEEPER, MARSHAL);

    private static final int CLAN_LEVEL = 5;
    private static final int NEAR = 200;
    private static final long GEMSTONES = 10L * SiegeClient.GEMSTONES;
    private static final Duration LENGTH = Duration.ofMinutes(120);
    /** Longer than the server takes to start and the game master to enter. */
    private static final Duration UNTIL_THE_END = Duration.ofSeconds(80);

    /** The advisory lock the test holds while the end of the siege has to wait at its commit. */
    private static final int HELD_END = 32_323;

    private static final Pattern OPENED = Pattern.compile("Siege of " + SiegeClient.CASTLE_NAME + " opened");
    private static final Duration OPENING_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /** Longer than two save windows. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private GameMaster marshal;
    private SiegeClient attacker;

    /** No server is running. The keeper has the castle. */
    void store() throws SQLException {
        for (String leader : List.of(SiegeClient.NAME, KEEPER)) {
            execute("""
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), '%1$sclan', %2$d, id FROM game.characters WHERE name = '%1$s'
                    RETURNING id)
                UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s'
                """.formatted(leader, CLAN_LEVEL));
        }
        execute("DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name = '%s'"
                .formatted(SiegeClient.NAME));
        SeededItems.store(connection, SiegeClient.NAME, Map.of(SiegeClient.GEMSTONE, GEMSTONES));
        execute("""
            INSERT INTO game.castle_states (castle_id, owner_clan_id)
            SELECT %1$d, k.id FROM game.clans k WHERE k.name = '%2$sclan'
            ON CONFLICT (castle_id) DO UPDATE SET owner_clan_id = excluded.owner_clan_id
            """.formatted(SiegeClient.CASTLE, KEEPER));
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET " + SiegeClient.PLACE + " WHERE name IN ('" + String.join("', '", NAMES)
                + "')");
        execute("UPDATE game.characters SET access_level = " + GameMaster.ACCESS_LEVEL + " WHERE name = '" + MARSHAL
                + "'");
    }

    void install() throws SQLException {
        execute("""
            CREATE CONSTRAINT TRIGGER held_siege_end AFTER DELETE ON game.castle_sieges
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(HELD_END));
    }

    /** No server is running, and the next one begins the siege. Without attackers it would be called off. */
    void letItBegin() throws SQLException {
        execute("""
            INSERT INTO game.castle_siege_clans (castle_id, clan_id, side)
            SELECT %d, k.id, 'ATTACKER' FROM game.clans k WHERE k.name = '%sclan'
            """.formatted(SiegeClient.CASTLE, SiegeClient.NAME));
        execute("UPDATE game.castle_states SET siege_at = now() - interval '1 minute' WHERE castle_id = "
                + SiegeClient.CASTLE);
    }

    /** No server is running, and the next one ends the siege. */
    void letItEnd() throws SQLException {
        execute("UPDATE game.castle_sieges SET began_at = now() - interval '%d seconds' WHERE castle_id = %d"
                .formatted(LENGTH.minus(UNTIL_THE_END).toSeconds(), SiegeClient.CASTLE));
        LateCommits.hold(connection, HELD_END);
    }

    /** A gate falls and a headquarters stands when the server is killed. */
    void playTheBeginning(P267Protocol protocol, LocalServers servers) throws Exception {
        // It is on record before everybody has been sent out, the attacker with them.
        servers.awaitGameLog(OPENED, OPENING_TIMEOUT);
        enter(protocol);
        CrashRunTest.await("the siege is under way", () -> count("castle_sieges") == 1);
        CrashRunTest.await("the gate is in sight", () -> marshal.sees(SiegeClient.GATE));
        assertThat(isBesideTheMarshal())
                .as("the attacker has entered the game on the battlefield")
                .isFalse();
        marshal.recall(SiegeClient.NAME);
        CrashRunTest.await("the attacker is on the battlefield", this::isBesideTheMarshal);
        attacker.build("headquarters", attacker::buildHeadquarters, () -> count("castle_siege_headquarters") == 1);
        marshal.fell(SiegeClient.GATE);
        CrashRunTest.await("the ruins are stored", () -> count("castle_siege_ruins") == 1);
    }

    /** What was before the kill is there, and the castle gets another owner right before the next one. */
    void playTheChange(P267Protocol protocol, LocalServers servers) throws Exception {
        servers.awaitGameLog(OPENED, OPENING_TIMEOUT);
        enter(protocol);
        assertThat(count("castle_sieges"))
                .as("sieges under way after the restart")
                .isOne();
        assertThat(count("castle_siege_headquarters"))
                .as("headquarters after the restart")
                .isOne();
        assertThat(count("castle_siege_ruins")).as("ruins after the restart").isOne();
        marshal.giveCastle(SiegeClient.CASTLE_NAME, attacker.objectId());
        CrashRunTest.await("the castle has another owner", () -> isOwnedBy(SiegeClient.NAME));
        TimeUnit.MILLISECONDS.sleep(random.nextLong(SAVES.toMillis()));
    }

    /** Until the end waits at its commit. */
    void playTheEnd(P267Protocol protocol) throws Exception {
        enter(protocol);
        CrashRunTest.await(
                "the end of the siege waits at its commit",
                () -> LateCommits.heldCommits(connection),
                held -> held == 1);
        TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
    }

    /** The server is killed, and the database still works on the end. */
    void letTheEndCommit() throws Exception {
        LateCommits.letGo(connection, HELD_END);
        CrashRunTest.await("the end that was open", () -> count("castle_sieges") == 0);
    }

    /** By the next server: the siege is over, and the castle is with who had it at the end. */
    void assertOver() throws SQLException {
        assertThat(count("castle_sieges")).as("sieges under way").isZero();
        assertThat(isOwnedBy(SiegeClient.NAME))
                .as("the attackers have the castle")
                .isTrue();
    }

    void assertNotBroken() throws Exception {
        for (GameClient client : List.of(marshal, attacker)) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    private void enter(P267Protocol protocol) throws Exception {
        marshal = new GameMaster(loop, MARSHAL);
        marshal.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        attacker = new SiegeClient(loop, SiegeClient.NAME);
        attacker.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private boolean isBesideTheMarshal() {
        final Position here = attacker.position();
        final Position there = marshal.position();
        return Math.hypot(here.x() - there.x(), here.y() - there.y()) < NEAR;
    }

    private boolean isOwnedBy(String leader) throws SQLException {
        return query("SELECT count(*) FROM game.castle_states s JOIN game.clans k ON k.id = s.owner_clan_id"
                        + " WHERE s.castle_id = %d AND k.name = '%sclan'".formatted(SiegeClient.CASTLE, leader))
                == 1;
    }

    /** The rows of the castle in this table. */
    private long count(String table) throws SQLException {
        return query("SELECT count(*) FROM game.%s WHERE castle_id = %d".formatted(table, SiegeClient.CASTLE));
    }

    private long query(String query) throws SQLException {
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
