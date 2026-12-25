/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.integration.crash.model.HeldAirship;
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
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** A clan summons its airship: the server goes down with it in the air, or it is put away once nobody is on board. */
@RequiredArgsConstructor
final class AirshipScenes {
    private static final long STONES = 100;
    private static final int FUEL = 600;
    private static final int CLAN_LEVEL = 5;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;

    /** Another controller where the airship puts its passengers ashore: that of the datapack is a walk away. */
    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_airship.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
                <spawn name="crash_airship">
                <npc id="%d" x="%d" y="%d" z="%d" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(
                        CaptainClient.CONTROLLER, AirshipLaws.SHORE_X + 50, AirshipLaws.SHORE_Y, AirshipLaws.SHORE_Z),
                StandardCharsets.UTF_8);
    }

    /** No server is running. */
    void store() throws SQLException {
        execute("DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name = '%s'"
                .formatted(CaptainClient.NAME));
        SeededItems.store(connection, CaptainClient.NAME, Map.of(AirshipLaws.STONE, STONES));
        execute("""
            INSERT INTO game.clans (id, name, clan_level, leader_character_id)
            SELECT uuidv7(), '%1$sclan', %2$d, id FROM game.characters WHERE name = '%1$s'
            """.formatted(CaptainClient.NAME, CLAN_LEVEL));
        execute("""
            UPDATE game.characters SET clan_id = clan.id, power_grade = 1, x = %2$d, y = %3$d, z = %4$d
            FROM game.clans clan WHERE clan.leader_character_id = characters.id AND characters.name = '%1$s'
            """.formatted(CaptainClient.NAME, AirshipLaws.SHORE_X, AirshipLaws.SHORE_Y, AirshipLaws.SHORE_Z));
        execute("""
            INSERT INTO game.airships (clan_id, fuel, summon_paid)
            SELECT clan_id, %d, false FROM game.characters WHERE name = '%s'
            """.formatted(FUEL, CaptainClient.NAME));
    }

    CaptainClient enter(P267Protocol protocol, CaptainClient.Stage goal) throws Exception {
        final CaptainClient captain = new CaptainClient(loop, goal);
        captain.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        assertThat(Math.hypot(
                        captain.position().x() - (double) AirshipLaws.SHORE_X,
                        captain.position().y() - (double) AirshipLaws.SHORE_Y))
                .as("the way from the shore to where the captain enters the game, %s", captain.position())
                .isLessThan(1);
        final HeldAirship stored = stored();
        loop.submit(() -> captain.begin(stored)).sync();
        return captain;
    }

    HeldAirship stored() throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT (SELECT coalesce(sum(i.count), 0) FROM game.items i
                            WHERE i.owner_id = c.id AND i.item_template_id = %d), a.summon_paid
                    FROM game.characters c JOIN game.airships a ON a.clan_id = c.clan_id WHERE c.name = '%s'
                    """.formatted(AirshipLaws.STONE, CaptainClient.NAME))) {
            row.next();
            return new HeldAirship(row.getLong(1), row.getBoolean(2));
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
