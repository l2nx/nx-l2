/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.residence;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

// resetTaxOfUnownedCastles touches every row of the table.
@Execution(ExecutionMode.SAME_THREAD)
class CastleStateRepositoryTest extends RepositoryTest {
    private static final AtomicInteger CASTLE_IDS = new AtomicInteger(1000);
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CastleStateRepository repository = DATA.repository(CastleStateRepository.class);

    private static int newCastleId() {
        return CASTLE_IDS.incrementAndGet();
    }

    private static void insertState(int castleId, UUID ownerId, int taxPercent) {
        JDBC.sql("INSERT INTO castle_states (castle_id, owner_clan_id, tax_percent) VALUES (?, ?, ?)")
                .param(castleId)
                .param(ownerId)
                .param(taxPercent)
                .update();
    }

    private static Map<String, Object> row(int castleId) {
        return JDBC.sql("SELECT * FROM castle_states WHERE castle_id = ?")
                .param(castleId)
                .query()
                .singleRow();
    }

    @Nested
    class FindCastleIdByOwnerClanId {
        @Test
        void findCastleIdByOwnerClanId_shouldReturnCastle_whenClanOwnsIt() {
            final int castleId = newCastleId();
            final UUID clanId = insertClan();
            insertState(castleId, clanId, 0);

            assertThat(repository.findCastleIdByOwnerClanId(clanId)).hasValue(castleId);
        }

        @Test
        void findCastleIdByOwnerClanId_shouldReturnEmpty_whenClanOwnsNoCastle() {
            assertThat(repository.findCastleIdByOwnerClanId(insertClan())).isEmpty();
        }
    }

    @Nested
    class ResetTaxOfUnownedCastles {
        @Test
        void resetTaxOfUnownedCastles_shouldResetOnlyCastlesWithoutOwner() {
            final int unownedCastleId = newCastleId();
            final int ownedCastleId = newCastleId();
            insertState(unownedCastleId, null, 30);
            insertState(ownedCastleId, insertClan(), 30);

            repository.resetTaxOfUnownedCastles();

            assertThat(row(unownedCastleId)).containsEntry("tax_percent", 0);
            assertThat(row(ownedCastleId)).containsEntry("tax_percent", 30);
        }
    }
}
