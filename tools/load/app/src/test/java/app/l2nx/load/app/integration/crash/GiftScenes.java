/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldGifts;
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

/** Dimensional items wait for a character: a line it never comes to the end of, and many that are taken at once. */
@RequiredArgsConstructor
final class GiftScenes {
    private static final int SHORT_LINES = 200;
    private static final long LONG_LINE = 100_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;

    /** No server is running. */
    void store() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                INSERT INTO game.character_premium_items (character_id, item_num, item_template_id, item_count, sender_name)
                SELECT id, line, %d, CASE line WHEN 1 THEN %d ELSE 1 END, 'crash'
                FROM game.characters, generate_series(1, %d) AS line WHERE name = '%s'
                """.formatted(GiftLaws.ITEM, LONG_LINE, 1 + SHORT_LINES, GiftClient.NAME));
        }
    }

    GiftClient enter(P267Protocol protocol) throws Exception {
        final GiftClient character = new GiftClient(loop, random.split());
        character.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldGifts stored = stored();
        loop.submit(() -> character.begin(stored)).sync();
        return character;
    }

    HeldGifts stored() throws SQLException {
        final Map<Integer, Long> waiting = new HashMap<>();
        long pieces = 0;
        try (Statement statement = connection.createStatement()) {
            try (ResultSet row = statement.executeQuery("""
                SELECT p.item_num, p.item_count FROM game.character_premium_items p
                JOIN game.characters c ON c.id = p.character_id WHERE c.name = '%s'
                """.formatted(GiftClient.NAME))) {
                while (row.next()) {
                    waiting.put(row.getInt(1), row.getLong(2));
                }
            }
            try (ResultSet row = statement.executeQuery("""
                SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                WHERE c.name = '%s' AND i.item_template_id = %d
                """.formatted(GiftClient.NAME, GiftLaws.ITEM))) {
                row.next();
                pieces = row.getLong(1);
            }
        }
        return new HeldGifts(waiting, pieces);
    }
}
