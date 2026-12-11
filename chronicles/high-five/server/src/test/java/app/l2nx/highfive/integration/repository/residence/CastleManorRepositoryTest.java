/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.residence.CastleManorRepository;
import app.l2nx.highfive.repository.residence.model.ManorProcurement;
import app.l2nx.highfive.repository.residence.model.ManorProduction;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.api.ListAssert;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

// replaceAll rewrites every row of both tables.
@Execution(ExecutionMode.SAME_THREAD)
class CastleManorRepositoryTest extends RepositoryTest {
    private static final AtomicInteger CASTLE_IDS = new AtomicInteger(8000);

    private final CastleManorRepository repository = new CastleManorRepository(JDBC, JDBC_TEMPLATE);

    private static void insertProduction(int castleId, int seedId, boolean nextPeriod, long amount) {
        JDBC.sql("""
            INSERT INTO castle_manor_productions
                (castle_id, seed_item_template_id, next_period, amount, start_amount, price)
            VALUES (?, ?, ?, ?, 100, 50)\
            """)
                .param(castleId)
                .param(seedId)
                .param(nextPeriod)
                .param(amount)
                .update();
    }

    private static void insertProcurement(int castleId, int cropId, boolean nextPeriod, long amount) {
        JDBC.sql("""
            INSERT INTO castle_manor_procurements
                (castle_id, crop_item_template_id, next_period, amount, start_amount, price, reward_type)
            VALUES (?, ?, ?, ?, 200, 70, 2)\
            """)
                .param(castleId)
                .param(cropId)
                .param(nextPeriod)
                .param(amount)
                .update();
    }

    private static ListAssert<Tuple> assertProductions(List<ManorProduction> actual) {
        return assertThat(actual.stream()
                .map(p -> tuple(p.seedId(), p.amount(), p.startAmount(), p.price()))
                .toList());
    }

    private static ListAssert<Tuple> assertProcurements(List<ManorProcurement> actual) {
        return assertThat(actual.stream()
                .map(p -> tuple(p.cropId(), p.amount(), p.startAmount(), p.price(), p.rewardType()))
                .toList());
    }

    @Nested
    class FindProductions {
        @Test
        void findProductions_shouldReturnRowsOfRequestedPeriod() {
            final int castleId = CASTLE_IDS.incrementAndGet();
            insertProduction(castleId, 5016, false, 10);
            insertProduction(castleId, 5016, true, 20);

            assertProductions(repository.findProductions(castleId, true)).containsExactly(tuple(5016, 20L, 100L, 50L));
        }
    }

    @Nested
    class FindProcurements {
        @Test
        void findProcurements_shouldReturnRowsOfRequestedPeriod() {
            final int castleId = CASTLE_IDS.incrementAndGet();
            insertProcurement(castleId, 5073, false, 30);
            insertProcurement(castleId, 5073, true, 40);

            assertProcurements(repository.findProcurements(castleId, false))
                    .containsExactly(tuple(5073, 30L, 200L, 70L, 2));
        }
    }

    @Nested
    class ReplaceCastle {
        @Test
        void replaceCastle_shouldReplaceBothPeriodsOfThatCastleOnly() {
            final int castleId = CASTLE_IDS.incrementAndGet();
            final int otherCastleId = CASTLE_IDS.incrementAndGet();
            insertProduction(castleId, 5018, false, 10);
            insertProcurement(castleId, 5075, true, 10);
            insertProduction(otherCastleId, 5016, false, 10);
            insertProcurement(otherCastleId, 5073, true, 10);

            repository.replaceCastle(
                    castleId,
                    List.of(new ManorProduction(5016, 1, 3, 2)),
                    List.of(new ManorProduction(5017, 4, 6, 5)),
                    List.of(new ManorProcurement(5073, 7, 8, 9, 1)),
                    List.of());

            assertProductions(repository.findProductions(castleId, false)).containsExactly(tuple(5016, 1L, 3L, 2L));
            assertProductions(repository.findProductions(castleId, true)).containsExactly(tuple(5017, 4L, 6L, 5L));
            assertProcurements(repository.findProcurements(castleId, false))
                    .containsExactly(tuple(5073, 7L, 8L, 9L, 1));
            assertThat(repository.findProcurements(castleId, true)).isEmpty();
            assertThat(repository.findProductions(otherCastleId, false)).hasSize(1);
            assertThat(repository.findProcurements(otherCastleId, true)).hasSize(1);
        }
    }
}
