/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleManorAggregate;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.CastleManorProcurementRepository;
import app.l2nx.highfive.repository.residence.CastleManorProductionRepository;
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

/** Every table of a castle's manor: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.RATES")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleManorAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    // Aden: the datapack's seeds of this castle are known to the manor.
    private static final int CASTLE_ID = 5;
    private static final UUID MANOR_ID = AggregateIds.named(CastleManorAggregate.TYPE, CASTLE_ID);

    private final CastleManorProductionRepository productionRows =
            DATA.repository(CastleManorProductionRepository.class);
    private final CastleManorProcurementRepository procurementRows =
            DATA.repository(CastleManorProcurementRepository.class);
    private final CastleManorManager manor = new CastleManorManager(productionRows, procurementRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private boolean allowManor;
    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);

    @BeforeEach
    void storeManor() {
        allowManor = GeneralConfig.ALLOW_MANOR;
        GeneralConfig.ALLOW_MANOR = true;
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastles()).thenReturn(List.of(castle));
        bind(CastleManager.class, CastleManager::getInstance, castles);
        bind(ItemData.class, ItemData::getInstance, mock(ItemData.class));
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM castle_manor_productions WHERE castle_id = ?")
                .param(CASTLE_ID)
                .update();
        JDBC.sql("DELETE FROM castle_manor_procurements WHERE castle_id = ?")
                .param(CASTLE_ID)
                .update();
        JDBC.sql("""
            INSERT INTO castle_manor_productions
                (castle_id, seed_item_template_id, next_period, amount, start_amount, price)
            VALUES (?, 5053, false, 10, 20, 100), (?, 5054, true, 20, 20, 100)\
            """).params(CASTLE_ID, CASTLE_ID).update();
        JDBC.sql("""
            INSERT INTO castle_manor_procurements
                (castle_id, crop_item_template_id, next_period, amount, start_amount, price, reward_type)
            VALUES (?, 5082, false, 4, 10, 100, 1), (?, 5079, true, 10, 10, 100, 2)\
            """).params(CASTLE_ID, CASTLE_ID).update();
        WorldLoopExtension.runInPass(manor::init);
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
        GeneralConfig.ALLOW_MANOR = allowManor;
        rateSettings.close();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(MANOR_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(productionRows.findAllByCastleId(CASTLE_ID))
                    .containsExactlyInAnyOrderElementsOf(manor.productionRows(CASTLE_ID));
            assertThat(procurementRows.findAllByCastleId(CASTLE_ID))
                    .containsExactlyInAnyOrderElementsOf(manor.procurementRows(CASTLE_ID));
        });
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                manor.getSeedProduct(CASTLE_ID, 5053, false).decreaseAmount(1);
                manor.getCropProcure(CASTLE_ID, 5082, false).decreaseAmount(1);
                manor.setNextSeedProduction(new ArrayList<>(List.of(new SeedProduction(5687, 5, 5, 5))), CASTLE_ID);
                manor.setNextCropProcure(new ArrayList<>(List.of(new CropProcure(5828, 3, 1, 3, 10))), CASTLE_ID);
            });

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldDeleteTheRowsMemoryDropped() {
            WorldLoopExtension.runInPass(() -> manor.resetManorData(CASTLE_ID));

            save();

            assertStoredAsMemoryHolds();
            assertThat(productionRows.findAllByCastleId(CASTLE_ID)).isEmpty();
            assertThat(procurementRows.findAllByCastleId(CASTLE_ID)).isEmpty();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(MANOR_ID));

            assertThat(actual).isFalse();
        }
    }
}
