/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.RegistrationClient.Office;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** Two leaders register their clans, one for the siege of a fortress and one for a war of the flags in a hall. Neither begins. */
@RequiredArgsConstructor
final class RegistrationScenes {
    static final int FORT = 118;
    /** The Wild Beast Reserve. */
    static final int HALL = 63;

    static final String OF_THE_FORTRESS = "crashregfort";
    static final String OF_THE_HALL = "crashreghall";
    static final List<String> NAMES = List.of(OF_THE_FORTRESS, OF_THE_HALL);

    private static final String MERCHANT_LINK = "Script FortressSiegeManager ";
    private static final Office MERCHANT = new Office(
            36_249,
            List.of(MERCHANT_LINK + "FortressSiegeManager-11.html"),
            MERCHANT_LINK + "register",
            SeededItems.ADENA,
            RegistrationLaws.PRICE_OF_A_FORTRESS);
    private static final Office MESSENGER = new Office(
            35_627,
            List.of(),
            "Script WildBeastReserve Register wQuest",
            RegistrationLaws.CERTIFICATE,
            RegistrationLaws.PRICE_OF_A_HALL);

    /** Not where the merchant of the datapack begins its walk. */
    private static final String PLACE_OF_THE_MERCHANT = "x = 121300, y = 93215, z = -2736";

    private static final String PLACE_OF_THE_MESSENGER = "x = 53508, y = -93746, z = -1584";
    private static final int CLAN_LEVEL = 5;
    /** By what the leader pays with. */
    private static final Map<Integer, Long> MEANS =
            Map.of(SeededItems.ADENA, 1_000_000L, RegistrationLaws.CERTIFICATE, 1L);

    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;

    /** A merchant that stands still. */
    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_registration.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
                <spawn name="crash_registration">
                <npc id="%d" x="121330" y="93215" z="-2736" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(MERCHANT.npc()),
                StandardCharsets.UTF_8);
    }

    /** No server is running. Two hours before a territory war no fortress takes registrations: the next one is far. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.territory_wars WHERE course = 'PLANNED';
            INSERT INTO game.territory_wars (begins_at, course) VALUES (now() + interval '7 days', 'PLANNED')
            """);
        execute(
                "DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name IN ('%s')"
                        .formatted(String.join("', '", NAMES)));
        for (String leader : NAMES) {
            final int currency = officeOf(leader).currency();
            SeededItems.store(connection, leader, Map.of(currency, MEANS.get(currency)));
            execute("""
                WITH clan AS (
                    INSERT INTO game.clans (id, name, clan_level, leader_character_id)
                    SELECT uuidv7(), '%1$sclan', %2$d, id FROM game.characters WHERE name = '%1$s'
                    RETURNING id)
                UPDATE game.characters SET clan_id = clan.id, power_grade = 1 FROM clan WHERE name = '%1$s'
                """.formatted(leader, CLAN_LEVEL));
        }
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET %s WHERE name = '%s'".formatted(PLACE_OF_THE_MERCHANT, OF_THE_FORTRESS));
        execute("UPDATE game.characters SET %s WHERE name = '%s'".formatted(PLACE_OF_THE_MESSENGER, OF_THE_HALL));
    }

    /** Whoever a kill has taken the registration from does it again. */
    List<RegistrationClient> enter(P267Protocol protocol) throws Exception {
        final List<RegistrationClient> leaders = new ArrayList<>();
        for (String name : NAMES) {
            final RegistrationClient leader = new RegistrationClient(loop, name, officeOf(name), isRegistered(name));
            leader.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            final long stored = stored(name);
            loop.submit(() -> leader.begin(stored)).sync();
            leaders.add(leader);
        }
        return leaders;
    }

    boolean areRegistered() throws SQLException {
        return isRegistered(OF_THE_FORTRESS) && isRegistered(OF_THE_HALL);
    }

    private boolean isRegistered(String leader) throws SQLException {
        return count("""
                SELECT count(*) FROM game.clans k JOIN game.characters c ON c.id = k.leader_character_id
                WHERE c.name = '%s' AND (
                    EXISTS (SELECT FROM game.fort_siege_clans WHERE clan_id = k.id AND fort_id = %d)
                    OR EXISTS (SELECT FROM game.clan_hall_siege_attackers WHERE clan_id = k.id AND clan_hall_id = %d))
                """.formatted(leader, FORT, HALL)) == 1;
    }

    private static Office officeOf(String leader) {
        return leader.equals(OF_THE_HALL) ? MESSENGER : MERCHANT;
    }

    /** How much the database has of what the leader pays with. */
    long stored(String leader) throws SQLException {
        return count("""
            SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
            WHERE c.name = '%s' AND i.item_template_id = %d
            """.formatted(leader, officeOf(leader).currency()));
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
