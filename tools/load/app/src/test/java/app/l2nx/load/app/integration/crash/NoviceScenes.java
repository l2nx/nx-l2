/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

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
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;

/** A novice beside a newbie guide. */
@RequiredArgsConstructor
final class NoviceScenes {
    private static final String PLACE = "x = 81340, y = 149410, z = -3464";
    /** Coupons are for the levels 6 to 19. */
    private static final int CHARACTER_LEVEL = 10;

    private static final long EXPERIENCE = 48_229;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;

    static void write(Path gameDistribution) throws IOException {
        Files.writeString(
                gameDistribution.resolve("data/spawns/Others/crash_novice.xml"),
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <list enabled="true" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="../../xsd/spawns.xsd">
                <spawn name="crash_novice">
                <npc id="%d" x="81360" y="149410" z="-3464" heading="0" respawnDelay="60" />
                </spawn>
                </list>
                """.formatted(NoviceClient.GUIDE),
                StandardCharsets.UTF_8);
    }

    /** No server is running. */
    void place() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("UPDATE game.characters SET character_level = %d, exp = %d, %s WHERE name = '%s'"
                    .formatted(CHARACTER_LEVEL, EXPERIENCE, PLACE, NoviceClient.NAME));
        }
    }

    NoviceClient enter(P267Protocol protocol) throws Exception {
        final NoviceClient novice = new NoviceClient(loop);
        novice.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final long stored = stored();
        loop.submit(() -> novice.begin(stored)).sync();
        return novice;
    }

    /** The coupons the database has of the novice. */
    long stored() throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                    WHERE c.name = '%s' AND i.item_template_id = %d
                    """.formatted(NoviceClient.NAME, NoviceLaws.COUPON))) {
            row.next();
            return row.getLong(1);
        }
    }
}
