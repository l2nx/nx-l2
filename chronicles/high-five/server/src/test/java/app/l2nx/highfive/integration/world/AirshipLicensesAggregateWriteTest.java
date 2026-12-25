/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.Items;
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
        JDBC.sql("INSERT INTO airships (clan_id, fuel, summon_paid) VALUES (?, 600, false), (?, 300, true)")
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
        void save_shouldWriteTheFuelOfAnAirshipInTheAir_andANewLicence() {
            final UUID buyer = clan(insertClan());
            WorldLoopExtension.runInPass(() -> {
                manager.registerLicense(registry.handleOf(buyer));
                manager.getNewAirShip(-200_000, 250_000, 1_000, 0, registry.handleOf(flying))
                        .helm()
                        .setFuel(420);
            });

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(licenseRows.findAll())
                    .containsExactlyInAnyOrder(
                            new AirshipLicense(flying, 420, false), new AirshipLicense(buyer, 600, false));
        }

        @Test
        void aPaidSummon_shouldOutliveARestart_untilItsAirshipIsPutAway() {
            final int clan = registry.handleOf(flying);
            final Player player = mock(Player.class);
            when(player.getClanId()).thenReturn(clan);
            final Vehicle airship;
            try (MockedStatic<Items> items = mockStatic(Items.class)) {
                items.when(() -> Items.chargeAll(any(), any(), any(), any())).thenReturn(true);
                airship = WorldLoopExtension.callInPass(() -> {
                    manager.paySummon(player, new ItemHolder(13_277, 5), null);
                    return manager.getNewAirShip(-200_000, 250_000, 1_000, 0, clan);
                });
            }
            save();

            assertThat(isPaidAfterARestart(clan)).isTrue();

            WorldLoopExtension.runInPass(() -> manager.putAway(airship));
            WorldLoopExtension.passAfter(Duration.ZERO);
            save();
            assertThat(isPaidAfterARestart(clan)).isFalse();
        }

        private boolean isPaidAfterARestart(int clan) {
            return licenseRows.findAll().stream()
                    .filter(row -> registry.handleOf(row.clanId()) == clan)
                    .findFirst()
                    .orElseThrow()
                    .summonPaid();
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
