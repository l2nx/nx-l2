/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldCastle;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** The lord of the castle of Dion deals with its chamberlain. */
@RequiredArgsConstructor
final class LordScenes {
    static final int CASTLE = 2;
    /** Beside the chamberlain. */
    static final String PLACE = "x = 22172, y = 160890, z = -2666";

    /** The gates can be made stronger while this fortress has a contract with the castle. */
    private static final int FORTRESS = 103;

    private static final long ADENA = 1_000_000_000;
    private static final long ADENA_OF_THE_CLAN = 100_000_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration PLAY = Duration.ofSeconds(45);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;
    private LordClient lord;

    /** No server is running. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name = '%s'
            """.formatted(LordClient.NAME));
        SeededItems.store(connection, LordClient.NAME, Map.of(SeededItems.ADENA, ADENA));
        execute("""
            WITH clan AS (
                INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                SELECT uuidv7(), '%1$sclan', 5, id FROM game.characters WHERE name = '%1$s'
                RETURNING id),
            member AS (
                UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s')
            INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location,
                custom_type1, custom_type2)
            SELECT uuidv7(), id, %2$d, %3$d, 0, 'CLANWH', 0, 0 FROM clan
            """.formatted(LordClient.NAME, SeededItems.ADENA, ADENA_OF_THE_CLAN));
        execute("""
            INSERT INTO game.castle_states (castle_id, owner_clan_id)
            SELECT %d, k.id FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id
            WHERE c.name = '%s'
            ON CONFLICT (castle_id) DO UPDATE SET owner_clan_id = excluded.owner_clan_id, treasury = 0
            """.formatted(CASTLE, LordClient.NAME));
        execute("""
            INSERT INTO game.fort_states (fort_id, contract_state, contracted_castle_id) VALUES (%d, 2, %d)
            ON CONFLICT (fort_id) DO UPDATE
            SET contract_state = excluded.contract_state, contracted_castle_id = excluded.contracted_castle_id
            """.formatted(FORTRESS, CASTLE));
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

    LordClient enter(P267Protocol protocol) throws Exception {
        lord = new LordClient(loop, random.split());
        lord.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldCastle stored = stored();
        loop.submit(() -> {
                    lord.begin(stored);
                    lord.play();
                })
                .sync();
        return lord;
    }

    /** Until the kill, which comes in the middle of it. */
    void play() throws Exception {
        TimeUnit.MILLISECONDS.sleep(PLAY.toMillis());
    }

    LordClient lord() {
        return lord;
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
                .adena(count("""
                    SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                    WHERE c.name = '%s' AND i.item_template_id = %d
                    """.formatted(LordClient.NAME, SeededItems.ADENA)))
                .treasury(count("SELECT treasury FROM game.castle_states WHERE castle_id = " + CASTLE))
                .gates(gates)
                .functions(levels(
                        "SELECT function_type, function_level FROM game.castle_functions WHERE castle_id = " + CASTLE))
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
