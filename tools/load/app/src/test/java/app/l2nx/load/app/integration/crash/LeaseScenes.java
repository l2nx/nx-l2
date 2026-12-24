/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/** Two clans, one with a clan hall and one with a fortress, whose functions the server charges for all the time. Nobody plays them. */
@RequiredArgsConstructor
final class LeaseScenes {
    /** Of an auction, and nobody bids for it. */
    static final int HALL = 25;
    /** At the border: no territory war comes there. */
    static final int FORT = 115;

    /** By residence: the leader of its clan. */
    static final Map<Integer, String> LEADERS = Map.of(HALL, "crashleasea", FORT, "crashleaseb");

    static final List<String> NAMES = List.copyOf(LEADERS.values());

    private static final int CLAN_LEVEL = 5;
    private static final long ADENA = 100_000_000;
    /** More than the clan has. */
    private static final int TOO_MUCH = 2_000_000_000;

    private final Connection connection;

    /** No server is running. */
    void store() throws SQLException {
        for (String leader : NAMES) {
            execute("""
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), '%1$sclan', %2$d, id FROM game.characters WHERE name = '%1$s'
                    RETURNING id),
                member AS (
                    UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s')
                INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location,
                    custom_type1, custom_type2)
                SELECT uuidv7(), id, %3$d, %4$d, 0, 'CLANWH', 0, 0 FROM clan
                """.formatted(leader, CLAN_LEVEL, SeededItems.ADENA, ADENA));
        }
        execute("""
            INSERT INTO game.clan_hall_states (clan_hall_id, owner_clan_id, paid_until, paid)
            SELECT %d, k.id, now() + interval '6 days', true
            FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id WHERE c.name = '%s'
            ON CONFLICT (clan_hall_id) DO UPDATE
            SET owner_clan_id = excluded.owner_clan_id, paid_until = excluded.paid_until, paid = excluded.paid
            """.formatted(HALL, LEADERS.get(HALL)));
        execute("DELETE FROM game.clan_hall_auctions WHERE clan_hall_id = " + HALL);
        execute("""
            INSERT INTO game.fort_states (fort_id, owner_clan_id, owned_since, siege_at, contract_state)
            SELECT %d, k.id, now(), now() + interval '6 days', 1
            FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id WHERE c.name = '%s'
            ON CONFLICT (fort_id) DO UPDATE
            SET owner_clan_id = excluded.owner_clan_id, owned_since = excluded.owned_since, siege_at = excluded.siege_at,
                contract_state = excluded.contract_state
            """.formatted(FORT, LEADERS.get(FORT)));
        storeFunctions("clan_hall_functions", "clan_hall_id", HALL);
        storeFunctions("fort_functions", "fort_id", FORT);
    }

    private void storeFunctions(String table, String column, int residence) throws SQLException {
        execute("DELETE FROM game.%s WHERE %s = %d".formatted(table, column, residence));
        execute("""
            INSERT INTO game.%s (%s, function_type, function_level, lease, rate_ms, ends_at)
            VALUES (%3$d, %4$d, 300, %5$d, %8$d, now()), (%3$d, %6$d, 40, %7$d, %8$d, now())
            """.formatted(
                        table,
                        column,
                        residence,
                        LeaseLaws.PAID,
                        LeaseLaws.PAID_FEE,
                        LeaseLaws.UNPAID,
                        TOO_MUCH,
                        LeaseLaws.PERIOD.toMillis()));
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
