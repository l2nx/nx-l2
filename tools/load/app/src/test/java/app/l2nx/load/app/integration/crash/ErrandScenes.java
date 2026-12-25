/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldErrands;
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
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** A dwarf runs its errands between a gatekeeper and a warehouse chief who stand side by side. */
@RequiredArgsConstructor
final class ErrandScenes {
    /** The list of destinations the page of the gatekeeper offers. */
    static final String TELEPORTS = "list1";

    private static final int X = 81_260;
    /** Of the second place, as near to both NPCs as the first one. */
    private static final int OTHER_X = 81_300;

    private static final int Y = 149_410;
    private static final int Z = -3_464;

    private static final int CHARACTER_LEVEL = 40;
    private static final long EXPERIENCE = 15_422_929;
    private static final long ADENA = 1_000_000_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;

    /** The gatekeeper, whom no spawn of the datapack has, only sends to the two places at its feet. */
    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_errands.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
                <spawn name="crash_errands">
                <npc id="%1$d" x="%3$d" y="%4$d" z="%5$d" heading="0" respawnDelay="60" />
                <npc id="%2$d" x="%3$d" y="%4$d" z="%5$d" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(ErrandClient.GATEKEEPER, ErrandClient.WAREHOUSE_CHIEF, X, Y, Z),
                StandardCharsets.UTF_8);
        Files.writeString(
                gameDistribution.resolve("data/teleporters/others/" + ErrandClient.GATEKEEPER + ".xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/teleporterData.xsd">
                <npc id="%1$d">
                <teleport name="%2$s" type="OTHER">
                <location name="Here" x="%3$d" y="%5$d" z="%6$d" feeCount="%7$d" />
                <location name="There" x="%4$d" y="%5$d" z="%6$d" feeCount="%7$d" />
                </teleport>
                </npc>
                </list>
                """.formatted(ErrandClient.GATEKEEPER, TELEPORTS, X, OTHER_X, Y, Z, ErrandLaws.FARE),
                StandardCharsets.UTF_8);
    }

    /** No server is running. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name = '%s'
            """.formatted(ErrandClient.NAME));
        SeededItems.store(connection, ErrandClient.NAME, Map.of(SeededItems.ADENA, ADENA, ErrandLaws.PROOF, 1L));
        execute("""
            UPDATE game.characters
            SET class_id = %1$d, base_class_id = %1$d, character_level = %2$d, exp = %3$d
            WHERE name = '%4$s'
            """.formatted(ErrandLaws.DWARVEN_FIGHTER, CHARACTER_LEVEL, EXPERIENCE, ErrandClient.NAME));
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET x = %d, y = %d, z = %d WHERE name = '%s'"
                .formatted(X, Y, Z, ErrandClient.NAME));
    }

    ErrandClient enter(P267Protocol protocol) throws Exception {
        final ErrandClient dwarf = new ErrandClient(loop, random.split());
        dwarf.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldErrands stored = stored();
        loop.submit(() -> dwarf.begin(stored)).sync();
        return dwarf;
    }

    HeldErrands stored() throws SQLException {
        return HeldErrands.builder()
                .adena(countOf(SeededItems.ADENA))
                .proofs(countOf(ErrandLaws.PROOF))
                .coupons(countOf(ErrandLaws.COUPON))
                .weapons(countOf(ErrandLaws.WEAPON))
                .build();
    }

    private long countOf(int templateId) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                    WHERE c.name = '%s' AND i.item_template_id = %d
                    """.formatted(ErrandClient.NAME, templateId))) {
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
