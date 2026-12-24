/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vehicle.repository.AirshipLicense;
import app.l2nx.highfive.vehicle.repository.AirshipLicensesAggregate;
import app.l2nx.highfive.vehicle.repository.AirshipRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AirshipLicensesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID AIRSHIP_LICENSES_ID = AggregateIds.named(AirshipLicensesAggregate.TYPE);

    private final AirshipRepository licenseRows = DATA.repository(AirshipRepository.class);
    private final AirShipManager manager = new AirShipManager(licenseRows, DATA.template());
    private final ClanTable clans = mock(ClanTable.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private MockedStatic<ClanTable> clanTable;
    private UUID flying;
    private UUID dissolved;

    @BeforeEach
    void storeLicenses() {
        new IdManager(registry);
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        flying = clan(insertClan());
        dissolved = insertClan();
        JDBC.sql("DELETE FROM airships").update();
        JDBC.sql("INSERT INTO airships (clan_id, fuel) VALUES (?, 600), (?, 300)")
                .params(flying, dissolved)
                .update();
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void releaseBridges() {
        clanTable.close();
    }

    private UUID clan(UUID id) {
        final Clan clan = mock(Clan.class);
        when(clan.getPersistentId()).thenReturn(id);
        when(clans.getClan(registry.handleOf(id))).thenReturn(clan);
        return id;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(AIRSHIP_LICENSES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheTableAsMemoryHoldsIt() {
            final UUID buyer = clan(insertClan());
            final AirShip landed = mock(AirShip.class);
            when(landed.getOwnerId()).thenReturn(registry.handleOf(flying));
            when(landed.getFuel()).thenReturn(420);
            WorldLoopExtension.runInPass(() -> {
                manager.registerLicense(registry.handleOf(buyer));
                manager.removeAirShip(landed);
            });

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(licenseRows.findAll())
                    .containsExactlyInAnyOrder(new AirshipLicense(flying, 420), new AirshipLicense(buyer, 600));
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
            clan(dissolved);

            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(AIRSHIP_LICENSES_ID));

            assertThat(actual).isFalse();
        }
    }
}
