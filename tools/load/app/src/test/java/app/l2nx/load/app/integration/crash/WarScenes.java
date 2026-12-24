/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.client.GameClient;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * One territory war over four servers, among the owners of the castles of Gludio, Dion and Giran: it begins before the first
 * kill, gates, a catapult and an outpost follow before the second one, and its end commits after the third one. Its time is
 * moved in the database while no server runs, so it lasts as long as always.
 */
@Slf4j
@RequiredArgsConstructor
final class WarScenes {
    /** A game master who fights for Gludio at the fortress of Dion. */
    private static final String RAIDER = "crashraider";
    /** A game master who brings the owner of Giran before its castle. */
    private static final String HERALD = "crashherald";

    static final List<String> NAMES = List.of(RAIDER, HERALD);

    private static final String PLACE_OF_THE_RAIDER = "x = 15800, y = 186900, z = -2927";
    private static final int GATE = 20_230_003;
    private static final int CATAPULT = 36_500;
    private static final int TERRITORY_OF_GLUDIO = 81;
    private static final int TERRITORY_OF_DION = 82;
    private static final int CAPTURED_WARDS = 2;

    private static final int GLADIATOR = 2;
    private static final int LEVEL = 40;
    private static final long EXPERIENCE = 15_422_929;
    private static final int NEAR = 200;
    private static final long GEMSTONES = 10L * SiegeClient.GEMSTONES_OF_AN_OUTPOST;

    private static final Duration LENGTH = Duration.ofMinutes(120);
    /** The advisory lock the test holds while the end of the war has to wait at its commit. */
    private static final int HELD_END = 32_324;

    /** The same for its first save. */
    private static final int HELD_BEGIN = 32_325;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    /** Longer than two save windows. */
    private static final Duration SAVES = Duration.ofSeconds(5);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private GameMaster raider;
    private GameMaster herald;
    private SiegeClient keeper;
    private boolean isBeginStored;

    /** No server is running, and the castles have their owners. */
    void store() throws SQLException {
        execute("""
            UPDATE game.characters
            SET clan_id = k.id, power_grade = 5, class_id = %1$d, base_class_id = %1$d, character_level = %2$d, exp = %3$d
            FROM game.clans k JOIN game.castle_states s ON s.owner_clan_id = k.id
            WHERE characters.name = '%4$s' AND s.castle_id = %5$d
            """.formatted(GLADIATOR, LEVEL, EXPERIENCE, RAIDER, TERRITORY_OF_GLUDIO - 80));
        execute("DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name = '%s'"
                .formatted(SiegeScenes.KEEPER));
        SeededItems.store(connection, SiegeScenes.KEEPER, Map.of(SiegeClient.GEMSTONE_OF_AN_OUTPOST, GEMSTONES));
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET " + PLACE_OF_THE_RAIDER + " WHERE name = '" + RAIDER + "'");
        execute("UPDATE game.characters SET " + SiegeClient.PLACE + " WHERE name = '" + HERALD + "'");
        execute("UPDATE game.characters SET access_level = " + GameMaster.ACCESS_LEVEL + " WHERE name IN ('"
                + String.join("', '", NAMES) + "')");
    }

    void install() throws SQLException {
        execute("""
            CREATE CONSTRAINT TRIGGER held_war_end AFTER UPDATE ON game.territory_wars
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
                WHEN (OLD.course = 'UNDER_WAY' AND NEW.course = 'OVER')
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(HELD_END));
        execute("""
            CREATE CONSTRAINT TRIGGER held_war_begin AFTER INSERT OR UPDATE ON game.territory_wars
                DEFERRABLE INITIALLY DEFERRED FOR EACH ROW WHEN (NEW.course = 'UNDER_WAY')
                EXECUTE FUNCTION crash_test.wait_for_the_test('%d')
            """.formatted(HELD_BEGIN));
    }

    /** No server is running, and the next one begins the war. Somebody has registered for it, whom the end forgets. */
    void letItBegin() throws SQLException {
        execute("DELETE FROM game.territory_wars WHERE course = 'PLANNED'");
        execute("INSERT INTO game.territory_wars (begins_at, course) VALUES (now() - interval '1 minute', 'PLANNED')");
        execute("""
            INSERT INTO game.territory_registrations (castle_id, registrant_id, registrant_type)
            SELECT %d, k.id, 'CLAN' FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id
            WHERE c.name = '%s'
            """.formatted(TERRITORY_OF_DION - 80, SiegeClient.NAME));
        LateCommits.hold(connection, HELD_BEGIN);
    }

    /**
     * No server is running, and the next one ends the war. Nobody carries a ward here, so the count of them is set; the begin
     * of a war clears it, and a war that goes on must not.
     */
    void letItEnd(Duration longestStart) throws SQLException {
        // The next server has to find the war under way; the end itself waits at its commit.
        final Duration left = longestStart.multipliedBy(3).dividedBy(2).plusSeconds(5);
        execute("UPDATE game.territory_wars SET begins_at = now() - interval '%d seconds' WHERE course = 'UNDER_WAY'"
                .formatted(LENGTH.minus(left).toSeconds()));
        execute("UPDATE game.territory_states SET captured_ward_count = %d WHERE territory_id = %d"
                .formatted(CAPTURED_WARDS, TERRITORY_OF_GLUDIO));
        LateCommits.hold(connection, HELD_END);
    }

    /** Until the first save of the war waits at its commit. */
    void playTheBeginning() throws Exception {
        CrashRunTest.await(
                "the first save of the war waits at its commit",
                () -> LateCommits.heldCommits(connection),
                held -> held == 1);
    }

    /** The server is killed. Either the war is stored, and goes on, or nobody knows of it, and it begins late. */
    void storeOrLoseTheBeginning() throws Exception {
        isBeginStored = random.nextBoolean();
        if (!isBeginStored) {
            LateCommits.loseHeldCommits(connection);
            CrashRunTest.await("the lost save is gone", () -> LateCommits.heldCommits(connection) == 0);
        }
        LateCommits.letGo(connection, HELD_BEGIN);
        if (isBeginStored) {
            CrashRunTest.await("the begin that was open", () -> wars("UNDER_WAY") == 1);
        } else {
            assertThat(wars("PLANNED")).as("the war is still planned").isOne();
        }
        log.info("The first save of the war is {}", isBeginStored ? "stored" : "lost");
    }

    /** The war goes on; a gate and a catapult fall, and an outpost stands. */
    void playTheFighting(P267Protocol protocol) throws Exception {
        if (isBeginStored) {
            assertThat(wars("UNDER_WAY")).as("wars under way after the restart").isOne();
        } else {
            CrashRunTest.await("the war begins late", () -> wars("UNDER_WAY") == 1);
        }
        enter(protocol);
        CrashRunTest.await(
                "the gate and the catapult are in sight", () -> raider.sees(GATE) && raider.seesNpc(CATAPULT));
        raider.fell(GATE);
        CrashRunTest.await("the ruins are stored", () -> count("SELECT count(*) FROM game.territory_war_ruins") >= 1);
        raider.killNpc(CATAPULT);
        CrashRunTest.await("the end of the catapult is stored", this::isCatapultStoredDestroyed);
        CrashRunTest.await("the kill counts for Gludio", () -> killsOfGludio() >= 1);

        assertThat(isKeeperBesideTheHerald())
                .as("the keeper has entered the game on the battlefield")
                .isFalse();
        herald.recall(SiegeScenes.KEEPER);
        CrashRunTest.await("the keeper is before the castle", this::isKeeperBesideTheHerald);
        keeper.build("outpost", keeper::buildOutpost, () -> outposts() == 1);
        assertNotBroken();
        TimeUnit.MILLISECONDS.sleep(random.nextLong(SAVES.toMillis()));
    }

    /** What was before the kill is there until the end, which waits at its commit. */
    void playTheEnd() throws Exception {
        assertThat(wars("UNDER_WAY")).as("wars under way after the restart").isOne();
        assertThat(count("SELECT count(*) FROM game.territory_war_ruins"))
                .as("ruins after the restart")
                .isPositive();
        assertThat(outposts()).as("outposts after the restart").isOne();
        assertThat(isCatapultStoredDestroyed()).as("the catapult is gone").isTrue();
        assertThat(killsOfGludio()).as("kills after the restart").isPositive();
        assertThat(count("SELECT captured_ward_count FROM game.territory_states WHERE territory_id = "
                        + TERRITORY_OF_GLUDIO))
                .as("captured wards after the restart")
                .isEqualTo(CAPTURED_WARDS);
        CrashRunTest.await(
                "the end of the war waits at its commit", () -> LateCommits.heldCommits(connection), held -> held == 1);
        TimeUnit.MILLISECONDS.sleep(SAVES.toMillis());
    }

    /** The server is killed, and the database still works on the end. */
    void letTheEndCommit() throws Exception {
        LateCommits.letGo(connection, HELD_END);
        CrashRunTest.await("the end that was open", () -> wars("OVER") == 1 && wars("UNDER_WAY") == 0);
    }

    /** By the next server: the war is over, the next one is planned, and nothing is left of this one. */
    void assertOver() throws SQLException {
        assertThat(wars("UNDER_WAY")).as("wars under way").isZero();
        assertThat(wars("OVER")).as("wars that are over").isOne();
        assertThat(wars("PLANNED")).as("wars that are planned").isOne();
        for (String table : List.of("territory_registrations", "territory_war_ruins", "territory_war_headquarters")) {
            assertThat(count("SELECT count(*) FROM game." + table)).as(table).isZero();
        }
    }

    private void enter(P267Protocol protocol) throws Exception {
        raider = new GameMaster(loop, RAIDER);
        raider.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        herald = new GameMaster(loop, HERALD);
        herald.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        keeper = new SiegeClient(loop, SiegeScenes.KEEPER);
        keeper.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    private void assertNotBroken() throws Exception {
        for (GameClient client : List.of(raider, herald, keeper)) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    private boolean isKeeperBesideTheHerald() {
        final Position here = keeper.position();
        final Position there = herald.position();
        return Math.hypot(here.x() - there.x(), here.y() - there.y()) < NEAR;
    }

    private long wars(String course) throws SQLException {
        return count("SELECT count(*) FROM game.territory_wars WHERE course = '" + course + "'");
    }

    private long outposts() throws SQLException {
        return count("SELECT count(*) FROM game.territory_war_headquarters WHERE outpost");
    }

    private long killsOfGludio() throws SQLException {
        return count("SELECT coalesce(sum(npc_kill_count), 0) FROM game.territory_states WHERE territory_id = "
                + TERRITORY_OF_GLUDIO);
    }

    private boolean isCatapultStoredDestroyed() throws SQLException {
        return count("SELECT count(*) FROM game.territory_states WHERE catapult_destroyed AND territory_id = "
                        + TERRITORY_OF_DION)
                == 1;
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
