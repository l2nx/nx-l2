/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldClan;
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
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** A leader has the clan grow, and brings it reputation for oaths, alliances, epaulettes and fame. */
@RequiredArgsConstructor
final class ClanScenes {
    private static final long REPUTATION = 200_000;
    private static final long SP = 10_000_000;
    private static final long FAME = 100_000;
    private static final int GLADIATOR = 2;
    private static final int CHARACTER_LEVEL = 40;
    private static final long EXPERIENCE = 15_422_929;
    private static final Map<Integer, Long> ITEMS = Map.of(
            SeededItems.ADENA, 1_000_000_000L,
            ClanLaws.BLOOD_MARK, 1L,
            ClanLaws.ALLIANCE_MANIFESTO, 1L,
            ClanLaws.SEAL_OF_ASPIRATION, 1L,
            ClanLaws.AIRSHIP_LICENCE, 1L,
            ClanLaws.BLOOD_OATH, 100_000L,
            ClanLaws.BLOOD_ALLIANCE, 10_000L,
            ClanLaws.EPAULETTE, 1_000_000L);
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;

    /** Those it deals with come to the bidders of {@link AuctionScenes}, and a clan of one may grow. */
    static void configure(Path gameDistribution, LocalServers servers) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_clan.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true">
                <spawn name="crash_clan">
                <npc id="%d" x="81060" y="149390" z="-3464" heading="0" respawnDelay="60" />
                <npc id="%d" x="81085" y="149380" z="-3464" heading="0" respawnDelay="60" />
                <npc id="%d" x="81110" y="149390" z="-3464" heading="0" respawnDelay="60" />
                <npc id="%d" x="81045" y="149410" z="-3464" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(
                                ClanClient.MASTER,
                                ClanClient.TRADER,
                                ClanClient.MANAGER_OF_FAME,
                                ClanClient.CONTROLLER_OF_AIRSHIPS),
                StandardCharsets.UTF_8);
        servers.configureGame(
                "Feature.ini",
                Map.of(
                        "ClanLevel6Requirement", "1",
                        "ClanLevel7Requirement", "1",
                        "ClanLevel8Requirement", "1",
                        "ClanLevel9Requirement", "1",
                        "ClanLevel10Requirement", "1"));
    }

    /** No server is running. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name = '%s'
            """.formatted(ClanClient.NAME));
        SeededItems.store(connection, ClanClient.NAME, ITEMS);
        execute("""
            WITH clan AS (
                INSERT INTO game.clans (id, name, clan_level, reputation_score, leader_character_id)
                SELECT uuidv7(), '%1$sclan', 0, %2$d, id FROM game.characters WHERE name = '%1$s'
                RETURNING id)
            UPDATE game.characters
            SET clan_id = clan.id, power_grade = 1, class_id = %3$d, base_class_id = %3$d, character_level = %4$d,
                exp = %5$d, sp = %6$d, fame = %7$d
            FROM clan WHERE name = '%1$s'
            """.formatted(ClanClient.NAME, REPUTATION, GLADIATOR, CHARACTER_LEVEL, EXPERIENCE, SP, FAME));
    }

    ClanClient enter(P267Protocol protocol) throws Exception {
        final ClanClient leader = new ClanClient(loop, random.split());
        leader.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldClan stored = stored();
        loop.submit(() -> leader.begin(stored)).sync();
        return leader;
    }

    HeldClan stored() throws SQLException {
        final Map<Integer, Long> items = new HashMap<>();
        try (Statement statement = connection.createStatement()) {
            try (ResultSet row = statement.executeQuery("""
                SELECT i.item_template_id, sum(i.count) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                WHERE c.name = '%s' GROUP BY i.item_template_id
                """.formatted(ClanClient.NAME))) {
                while (row.next()) {
                    items.put(row.getInt(1), row.getLong(2));
                }
            }
            try (ResultSet row = statement.executeQuery("""
                SELECT k.clan_level, k.reputation_score, c.sp, c.fame,
                    EXISTS (SELECT 1 FROM game.airships a WHERE a.clan_id = k.id)
                FROM game.characters c JOIN game.clans k ON k.leader_character_id = c.id WHERE c.name = '%s'
                """.formatted(ClanClient.NAME))) {
                row.next();
                return HeldClan.builder()
                        .level(row.getInt(1))
                        .airship(row.getBoolean(5))
                        .reputation(row.getLong(2))
                        .sp(row.getLong(3))
                        .fame(row.getLong(4))
                        .items(items)
                        .build();
            }
        }
    }

    private void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
