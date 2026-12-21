/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.clan;

import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.highfive.repository.clan.model.ClanSkill;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Writes by the natural key: the surrogate id of the table is never read, and a clan-wide skill's {@code NULL} pledge
 * type needs {@code IS NOT DISTINCT FROM}, which a delete by an entity id would not compare.
 */
@Repository
@RequiredArgsConstructor
public class ClanSkillRepository implements PartWriter<ClanSkill> {
    /** Legacy pledge type of a skill of the whole clan rather than of one sub-unit; stored as NULL. */
    public static final int CLAN_WIDE = -2;

    private static final String SELECT_ALL = "SELECT clan_id, skill_id, skill_level, pledge_type FROM clan_skills";
    private static final String SELECT_OF_CLAN = SELECT_ALL + " WHERE clan_id = ?";
    private static final String UPSERT = """
        INSERT INTO clan_skills (clan_id, skill_id, skill_level, pledge_type)
        VALUES (?, ?, ?, ?)
        ON CONFLICT (clan_id, skill_id, pledge_type) DO UPDATE SET skill_level = EXCLUDED.skill_level\
        """;
    private static final String DELETE = """
        DELETE FROM clan_skills
        WHERE clan_id = ? AND skill_id = ? AND pledge_type IS NOT DISTINCT FROM ?\
        """;

    private final JdbcClient jdbcClient;

    public List<ClanSkill> findAll() {
        return jdbcClient.sql(SELECT_ALL).query((rs, rowNum) -> toSkill(rs)).list();
    }

    public List<ClanSkill> findAllByClanId(UUID clanId) {
        return jdbcClient
                .sql(SELECT_OF_CLAN)
                .param(clanId)
                .query((rs, rowNum) -> toSkill(rs))
                .list();
    }

    @Override
    public List<ClanSkill> insert(List<ClanSkill> rows) {
        rows.forEach(this::upsert);
        return rows;
    }

    @Override
    public List<ClanSkill> update(List<ClanSkill> rows) {
        rows.forEach(this::upsert);
        return rows;
    }

    @Override
    public void delete(Collection<ClanSkill> rows) {
        rows.forEach(row -> jdbcClient
                .sql(DELETE)
                .params(
                        row.id().clanId(),
                        row.id().skillId(),
                        storedPledgeType(row.id().pledgeType()))
                .update());
    }

    private void upsert(ClanSkill row) {
        jdbcClient
                .sql(UPSERT)
                .params(
                        row.id().clanId(),
                        row.id().skillId(),
                        row.skillLevel(),
                        storedPledgeType(row.id().pledgeType()))
                .update();
    }

    private static Integer storedPledgeType(int pledgeType) {
        return pledgeType == CLAN_WIDE ? null : pledgeType;
    }

    private static ClanSkill toSkill(ResultSet rs) throws SQLException {
        final Integer pledgeType = rs.getObject("pledge_type", Integer.class);
        return ClanSkill.builder()
                .id(ClanSkill.Key.builder()
                        .clanId(rs.getObject("clan_id", UUID.class))
                        .skillId(rs.getInt("skill_id"))
                        .pledgeType(pledgeType == null ? CLAN_WIDE : pledgeType)
                        .build())
                .skillLevel(rs.getInt("skill_level"))
                .build();
    }
}
