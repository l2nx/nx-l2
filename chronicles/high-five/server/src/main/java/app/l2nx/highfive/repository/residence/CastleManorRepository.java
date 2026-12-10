/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.residence;

import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class CastleManorRepository {
    private static final String SELECT_PRODUCTIONS = """
        SELECT seed_item_template_id, amount, start_amount, price
        FROM castle_manor_productions
        WHERE castle_id = ? AND next_period = ?
        ORDER BY seed_item_template_id\
        """;
    private static final String SELECT_PROCUREMENTS = """
        SELECT crop_item_template_id, amount, start_amount, price, reward_type
        FROM castle_manor_procurements
        WHERE castle_id = ? AND next_period = ?
        ORDER BY crop_item_template_id\
        """;
    private static final String INSERT_PRODUCTION = """
        INSERT INTO castle_manor_productions
            (castle_id, seed_item_template_id, next_period, amount, start_amount, price)
        VALUES (?, ?, ?, ?, ?, ?)\
        """;
    private static final String INSERT_PROCUREMENT = """
        INSERT INTO castle_manor_procurements
            (castle_id, crop_item_template_id, next_period, amount, start_amount, price, reward_type)
        VALUES (?, ?, ?, ?, ?, ?, ?)\
        """;
    private static final String DELETE_PRODUCTIONS_BY_CASTLE =
            "DELETE FROM castle_manor_productions WHERE castle_id = ?";
    private static final String DELETE_PROCUREMENTS_BY_CASTLE =
            "DELETE FROM castle_manor_procurements WHERE castle_id = ?";

    private final JdbcClient jdbcClient;
    private final JdbcTemplate jdbcTemplate;

    public List<SeedProduction> findProductions(int castleId, boolean nextPeriod) {
        return jdbcClient
                .sql(SELECT_PRODUCTIONS)
                .param(castleId)
                .param(nextPeriod)
                .query((rs, rowNum) -> new SeedProduction(
                        rs.getInt("seed_item_template_id"),
                        rs.getLong("amount"),
                        rs.getLong("price"),
                        rs.getLong("start_amount")))
                .list();
    }

    public List<CropProcure> findProcurements(int castleId, boolean nextPeriod) {
        return jdbcClient
                .sql(SELECT_PROCUREMENTS)
                .param(castleId)
                .param(nextPeriod)
                .query((rs, rowNum) -> new CropProcure(
                        rs.getInt("crop_item_template_id"),
                        rs.getLong("amount"),
                        rs.getInt("reward_type"),
                        rs.getLong("start_amount"),
                        rs.getLong("price")))
                .list();
    }

    @Transactional
    public void replaceCastle(
            int castleId,
            Collection<SeedProduction> production,
            Collection<SeedProduction> productionNext,
            Collection<CropProcure> procure,
            Collection<CropProcure> procureNext) {
        jdbcClient.sql(DELETE_PRODUCTIONS_BY_CASTLE).param(castleId).update();
        jdbcClient.sql(DELETE_PROCUREMENTS_BY_CASTLE).param(castleId).update();
        insertProductions(castleId, false, production);
        insertProductions(castleId, true, productionNext);
        insertProcurements(castleId, false, procure);
        insertProcurements(castleId, true, procureNext);
    }

    private void insertProductions(int castleId, boolean nextPeriod, Collection<SeedProduction> productions) {
        final List<Object[]> rows = new ArrayList<>(productions.size());
        for (SeedProduction production : productions) {
            rows.add(new Object[] {
                castleId,
                production.getId(),
                nextPeriod,
                production.getAmount(),
                production.getStartAmount(),
                production.getPrice()
            });
        }

        jdbcTemplate.batchUpdate(INSERT_PRODUCTION, rows);
    }

    private void insertProcurements(int castleId, boolean nextPeriod, Collection<CropProcure> procurements) {
        final List<Object[]> rows = new ArrayList<>(procurements.size());
        for (CropProcure procurement : procurements) {
            rows.add(new Object[] {
                castleId,
                procurement.getId(),
                nextPeriod,
                procurement.getAmount(),
                procurement.getStartAmount(),
                procurement.getPrice(),
                procurement.getReward()
            });
        }

        jdbcTemplate.batchUpdate(INSERT_PROCUREMENT, rows);
    }
}
