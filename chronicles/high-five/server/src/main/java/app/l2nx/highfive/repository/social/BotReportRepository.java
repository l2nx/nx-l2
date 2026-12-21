/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.social;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.repository.References;
import app.l2nx.highfive.repository.social.model.BotReport;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BotReportRepository {
    private static final String SELECT_ALL =
            "SELECT bot_character_id, reporter_character_id, reported_at FROM bot_reports";
    private static final String UPSERT = """
        INSERT INTO bot_reports (bot_character_id, reporter_character_id, reported_at)
        VALUES (?, ?, ?)
        ON CONFLICT (bot_character_id, reporter_character_id) DO UPDATE SET reported_at = EXCLUDED.reported_at\
        """;
    private static final String DELETE =
            "DELETE FROM bot_reports WHERE bot_character_id = ? AND reporter_character_id = ?";

    private final JdbcClient jdbcClient;
    private final IdentityRegistry registry;

    public List<BotReport> findAll() {
        return jdbcClient
                .sql(SELECT_ALL)
                .query((rs, rowNum) -> BotReport.builder()
                        .botId(registry.handleOf(rs.getObject("bot_character_id", UUID.class)))
                        .reporterId(registry.handleOf(rs.getObject("reporter_character_id", UUID.class)))
                        .reportedAt(JdbcTimes.instant(rs, "reported_at"))
                        .build())
                .list();
    }

    public void save(BotReport report) {
        jdbcClient
                .sql(UPSERT)
                .params(
                        References.required(registry, report.botId()),
                        References.required(registry, report.reporterId()),
                        JdbcTimes.utc(report.reportedAt()))
                .update();
    }

    // A released handle names a deleted character, whose reports went with it.
    public void delete(BotReport report) {
        final Optional<UUID> bot = registry.findId(report.botId());
        final Optional<UUID> reporter = registry.findId(report.reporterId());
        if (bot.isPresent() && reporter.isPresent()) {
            jdbcClient.sql(DELETE).params(bot.get(), reporter.get()).update();
        }
    }
}
