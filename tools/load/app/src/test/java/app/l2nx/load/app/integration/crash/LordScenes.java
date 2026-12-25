/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldCastle;
import app.l2nx.load.app.integration.crash.model.HeldHarvest;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** The lord of the castle of Dion deals with its chamberlain, and a grower with the manager of its manor. */
@RequiredArgsConstructor
final class LordScenes {
    static final int CASTLE = 2;
    /** Beside the chamberlain. */
    static final String PLACE = "x = 22172, y = 160890, z = -2666";
    /** Beside the manager of the manor. */
    static final String PLACE_OF_THE_GROWER = "x = 17910, y = 144184, z = -3051";

    static final Set<String> NAMES = Set.of(LordClient.NAME, GrowerClient.NAME);

    /** The gates can be made stronger while this fortress has a contract with the castle. */
    private static final int FORTRESS = 103;

    private static final long ADENA = 1_000_000_000;
    private static final long ADENA_OF_THE_CLAN = 100_000_000;
    private static final long CROPS = 100_000;
    /** The grower does not come to the end of it, and the limits of the manor allow it. */
    private static final int PLAN = 4_000;
    /** What the treasury pays for a period of the manor. */
    static final long PRICE_OF_A_PERIOD = PLAN * (ManorLaws.SEED_COST + ManorLaws.CROP_PRICE);

    /** By the kind a manor names it. */
    private static final int REWARD_TYPE = 1;

    /** The lord does not come to the end of them. */
    private static final int EARNED = 200;

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private LordClient lord;
    private GrowerClient grower;

    /** The manor changes its period at an hour far from the run, whenever it is. */
    static void setTheHoursOfTheManor(LocalServers servers) {
        final int hour = LocalTime.now().getHour();
        servers.setGame(
                "l2nx.manor.changes-at", LocalTime.of((hour + 12) % 24, 0).toString());
        servers.setGame(
                "l2nx.manor.approved-at", LocalTime.of((hour + 11) % 24, 30).toString());
    }

    /** Another warehouse keeper of the castle, beside the chamberlain. */
    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_castle_keeper.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
                <spawn name="crash_castle_keeper">
                <npc id="%d" x="22200" y="160920" z="-2666" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(LordClient.KEEPER),
                StandardCharsets.UTF_8);
    }

    /** No server is running. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name IN ('%s')
            """.formatted(String.join("', '", NAMES)));
        SeededItems.store(connection, LordClient.NAME, Map.of(SeededItems.ADENA, ADENA));
        SeededItems.store(connection, GrowerClient.NAME, Map.of(SeededItems.ADENA, ADENA, ManorLaws.CROP, CROPS));
        execute("""
            WITH clan AS (
                INSERT INTO game.clans (id, name, clan_level, leader_character_id, blood_alliance_count)
                SELECT uuidv7(), '%1$sclan', 5, id, %4$d FROM game.characters WHERE name = '%1$s'
                RETURNING id),
            member AS (
                UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s')
            INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location,
                custom_type1, custom_type2)
            SELECT uuidv7(), id, %2$d, %3$d, 0, 'CLANWH', 0, 0 FROM clan
            """.formatted(LordClient.NAME, SeededItems.ADENA, ADENA_OF_THE_CLAN, EARNED));
        execute("""
            INSERT INTO game.castle_states (castle_id, owner_clan_id, manor_period_started_at)
            SELECT %d, k.id, now() FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id
            WHERE c.name = '%s'
            ON CONFLICT (castle_id) DO UPDATE
            SET owner_clan_id = excluded.owner_clan_id, treasury = 0,
                manor_period_started_at = excluded.manor_period_started_at
            """.formatted(CASTLE, LordClient.NAME));
        execute("""
            INSERT INTO game.fort_states (fort_id, contract_state, contracted_castle_id) VALUES (%d, 2, %d)
            ON CONFLICT (fort_id) DO UPDATE
            SET contract_state = excluded.contract_state, contracted_castle_id = excluded.contracted_castle_id
            """.formatted(FORTRESS, CASTLE));
        execute("""
            DELETE FROM game.castle_manor_productions WHERE castle_id = %1$d;
            DELETE FROM game.castle_manor_procurements WHERE castle_id = %1$d;
            INSERT INTO game.castle_manor_productions (
                castle_id, seed_item_template_id, next_period, amount, start_amount, price)
            SELECT %1$d, %2$d, is_next, %3$d, %3$d, %4$d FROM unnest(ARRAY[false, true]) AS is_next;
            INSERT INTO game.castle_manor_procurements (
                castle_id, crop_item_template_id, next_period, amount, start_amount, price, reward_type)
            SELECT %1$d, %5$d, is_next, %3$d, %3$d, %6$d, %7$d FROM unnest(ARRAY[false, true]) AS is_next
            """.formatted(
                CASTLE, ManorLaws.SEED, PLAN, ManorLaws.SEED_PRICE, ManorLaws.CROP, ManorLaws.CROP_PRICE, REWARD_TYPE));
    }

    /** No server is running, and the next one begins a new period when it starts. */
    void letThePeriodEnd() throws SQLException {
        execute("UPDATE game.castle_states SET manor_period_started_at = now() - interval '2 days' WHERE castle_id = "
                + CASTLE);
    }

    /**
     * No server is running, and one is about to start. Gates are only sold while the results of the Seven Signs are counted; a
     * server that finds no time of the last save begins those minutes anew.
     */
    void letGatesBeSold() throws SQLException {
        execute("""
            INSERT INTO game.seven_signs_status (id, current_cycle, festival_cycle, active_period)
            VALUES (0, 1, 1, 'COMP_RESULTS')
            ON CONFLICT (id) DO UPDATE SET active_period = excluded.active_period, saved_at = NULL
            """);
    }

    void enter(P267Protocol protocol) throws Exception {
        lord = new LordClient(loop, random.split());
        lord.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldCastle stored = stored();
        loop.submit(() -> {
                    lord.begin(stored);
                    lord.play();
                })
                .sync();
        grower = new GrowerClient(loop, random.split());
        grower.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldHarvest harvest = storedHarvest();
        loop.submit(() -> grower.begin(harvest)).sync();
    }

    LordClient lord() {
        return lord;
    }

    GrowerClient grower() {
        return grower;
    }

    void assertNotBroken() throws Exception {
        for (DialogClient<?> client : List.of(lord, grower)) {
            if (client.stopped().isDone()) {
                client.stopped().get();
                throw new AssertionError(client.account() + " was thrown out");
            }
        }
    }

    HeldHarvest storedHarvest() throws SQLException {
        return HeldHarvest.builder()
                .adena(countOf(GrowerClient.NAME, SeededItems.ADENA))
                .seeds(countOf(GrowerClient.NAME, ManorLaws.SEED))
                .crops(countOf(GrowerClient.NAME, ManorLaws.CROP))
                .rewards(countOf(GrowerClient.NAME, ManorLaws.REWARD))
                .build();
    }

    HeldCastle stored() throws SQLException {
        final Map<Integer, Integer> doors =
                levels("SELECT door_id, hp_ratio FROM game.castle_door_upgrades WHERE castle_id = " + CASTLE);
        final Map<Integer, Integer> gates = new HashMap<>();
        LordLaws.GATES.forEach((gate, ofGate) -> {
            final Integer level = doors.get(ofGate.iterator().next());
            if (level != null) {
                gates.put(gate, level);
            }
        });
        return HeldCastle.builder()
                .adena(countOf(LordClient.NAME, SeededItems.ADENA))
                .treasury(count("SELECT treasury FROM game.castle_states WHERE castle_id = " + CASTLE))
                .gates(gates)
                .functions(levels(
                        "SELECT function_type, function_level FROM game.castle_functions WHERE castle_id = " + CASTLE))
                .earned(count("""
                    SELECT k.blood_alliance_count FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id
                    WHERE c.name = '%s'
                    """.formatted(LordClient.NAME)))
                .alliances(countOf(LordClient.NAME, ClanLaws.BLOOD_ALLIANCE))
                .oaths(countOf(LordClient.NAME, ClanLaws.BLOOD_OATH))
                .build();
    }

    private Map<Integer, Integer> levels(String query) throws SQLException {
        final Map<Integer, Integer> levels = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery(query)) {
            while (row.next()) {
                levels.put(row.getInt(1), row.getInt(2));
            }
        }
        return levels;
    }

    private long countOf(String owner, int templateId) throws SQLException {
        return count("""
            SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
            WHERE c.name = '%s' AND i.item_template_id = %d
            """.formatted(owner, templateId));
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
