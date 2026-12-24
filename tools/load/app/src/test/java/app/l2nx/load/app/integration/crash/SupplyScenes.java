/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldSupplies;
import app.l2nx.load.app.integration.server.LocalServers;
import app.l2nx.load.protocol.p267.P267Protocol;
import io.netty.channel.EventLoop;
import java.io.IOException;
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

/** A character uses up what it has in the bag. It needs nobody and stands where all others do. */
@RequiredArgsConstructor
final class SupplyScenes {
    private static final int SCAVENGER = 54;
    private static final int CHARACTER_LEVEL = 40;
    private static final long EXPERIENCE = 15_422_929;
    private static final int CRYSTALLIZE = 248;
    /** They do not stack, and the bag has room for 80 things. */
    private static final int WEAPONS = 50;

    private static final long BOXES = 1_000;
    private static final long POTIONS = 1_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;

    static void configure(LocalServers servers) throws IOException {
        servers.configureGame("Player.ini", Map.of("EnchantChanceElementStone", "100"));
    }

    /** No server is running. */
    void store() throws SQLException {
        execute("DELETE FROM game.items USING game.characters WHERE owner_id = characters.id AND characters.name = '%s'"
                .formatted(SupplyClient.NAME));
        final Map<Integer, Long> supplies = new HashMap<>(
                Map.of(SupplyLaws.STONE, SupplyLaws.STONES, SupplyLaws.BOX, BOXES, SupplyLaws.POTION, POTIONS));
        SupplyLaws.ARMOURS.forEach(armour -> supplies.put(armour, 1L));
        SeededItems.store(connection, SupplyClient.NAME, supplies);
        for (int i = 0; i < WEAPONS; i++) {
            SeededItems.store(connection, SupplyClient.NAME, Map.of(SupplyLaws.WEAPON, 1L));
        }
        execute("""
            WITH supplied AS (
                UPDATE game.characters SET class_id = %1$d, base_class_id = %1$d, character_level = %2$d, exp = %3$d
                WHERE name = '%4$s' RETURNING id)
            INSERT INTO game.character_skills (character_id, class_index, skill_id, skill_level)
            SELECT id, 0, %5$d, 1 FROM supplied
            """.formatted(SCAVENGER, CHARACTER_LEVEL, EXPERIENCE, SupplyClient.NAME, CRYSTALLIZE));
    }

    SupplyClient enter(P267Protocol protocol) throws Exception {
        final SupplyClient character = new SupplyClient(loop, random.split());
        character.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldSupplies stored = stored();
        loop.submit(() -> character.begin(stored)).sync();
        return character;
    }

    HeldSupplies stored() throws SQLException {
        return HeldSupplies.builder()
                .stones(countOf(SupplyLaws.STONE))
                .weapons(countOf(SupplyLaws.WEAPON))
                .crystals(countOf(SupplyLaws.CRYSTAL))
                .boxes(countOf(SupplyLaws.BOX))
                .contents(countOf(SupplyLaws.CONTENT))
                .potions(countOf(SupplyLaws.POTION))
                .build();
    }

    private long countOf(int templateId) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
                    WHERE c.name = '%s' AND i.item_template_id = %d
                    """.formatted(SupplyClient.NAME, templateId))) {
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
