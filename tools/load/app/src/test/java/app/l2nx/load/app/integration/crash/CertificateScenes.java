/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.HeldCertificates;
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
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;

/** A soultaker has two subclasses certified, all the time. */
@RequiredArgsConstructor
final class CertificateScenes {
    private static final int SOULTAKER = 95;
    private static final int SORCERER = 12;
    private static final int WARLOCK = 14;
    /** High enough for every certificate. */
    private static final int LEVEL = 80;

    private static final long EXPERIENCE = 3_075_966_164L;
    private static final long ADENA = 2_000_000_000;
    private static final Duration ENTRY_TIMEOUT = Duration.ofSeconds(60);

    private final EventLoop loop;
    private final Connection connection;
    private final SplittableRandom random;

    /** No server is running. */
    void store() throws SQLException {
        execute("""
            DELETE FROM game.items USING game.characters
            WHERE owner_id = characters.id AND characters.name = '%s'
            """.formatted(CertificateClient.NAME));
        SeededItems.store(connection, CertificateClient.NAME, Map.of(SeededItems.ADENA, ADENA));
        execute("""
            WITH adept AS (
                UPDATE game.characters
                SET class_id = %2$d, base_class_id = %2$d, character_level = %3$d, exp = %4$d
                WHERE name = '%1$s'
                RETURNING id),
            no_shortcuts AS (DELETE FROM game.character_shortcuts USING adept WHERE character_id = id),
            no_skills AS (DELETE FROM game.character_skills USING adept WHERE character_id = id),
            quest AS (
                INSERT INTO game.character_quests (character_id, quest_name, name, content)
                SELECT id, 'Q00136_MoreThanMeetsTheEye', '<state>', 'Completed' FROM adept)
            INSERT INTO game.character_subclasses (character_id, class_index, class_id, exp, class_level)
            SELECT id, class_index, class_id, %4$d, %3$d
            FROM adept, (VALUES (1, %5$d), (2, %6$d)) AS subclass (class_index, class_id)
            """.formatted(CertificateClient.NAME, SOULTAKER, LEVEL, EXPERIENCE, SORCERER, WARLOCK));
    }

    /** No server is running. */
    void place() throws SQLException {
        execute("UPDATE game.characters SET %s WHERE name = '%s'"
                .formatted(CertificateClient.PLACE, CertificateClient.NAME));
    }

    CertificateClient enter(P267Protocol protocol) throws Exception {
        final CertificateClient adept = new CertificateClient(loop, random.split(), storedClass());
        adept.enter(protocol).get(ENTRY_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        final HeldCertificates stored = stored();
        loop.submit(() -> adept.begin(stored)).sync();
        return adept;
    }

    HeldCertificates stored() throws SQLException {
        final Map<String, Integer> proofs = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("""
                    SELECT v.name, v.content, coalesce(i.item_template_id, 0)
                    FROM game.character_variables v
                    JOIN game.characters c ON c.id = v.character_id
                    LEFT JOIN game.items i ON i.id::text = v.content
                    WHERE c.name = '%s' AND v.content <> '0' AND v.name IN ('%s')
                    """.formatted(
                                CertificateClient.NAME,
                                CertificateLaws.CERTIFICATES.stream()
                                        .map(CertificateLaws.Certificate::name)
                                        .collect(Collectors.joining("', '"))))) {
            while (row.next()) {
                final String proof = row.getString(2);
                proofs.put(
                        row.getString(1),
                        CertificateLaws.isASkill(proof) ? CertificateLaws.skill(proof) : row.getInt(3));
            }
        }
        return new HeldCertificates(
                count("""
            SELECT coalesce(sum(i.count), 0) FROM game.items i JOIN game.characters c ON c.id = i.owner_id
            WHERE c.name = '%s' AND i.item_template_id = %d
            """.formatted(CertificateClient.NAME, SeededItems.ADENA)), Map.copyOf(proofs));
    }

    private int storedClass() throws SQLException {
        return (int) count("""
            SELECT coalesce(max(s.class_index), 0) FROM game.characters c
            LEFT JOIN game.character_subclasses s ON s.character_id = c.id AND s.class_id = c.class_id
            WHERE c.name = '%s'
            """.formatted(CertificateClient.NAME));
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
