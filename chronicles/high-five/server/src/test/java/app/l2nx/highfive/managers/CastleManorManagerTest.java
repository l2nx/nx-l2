/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.CastleManorProcurementRepository;
import app.l2nx.highfive.repository.residence.CastleManorProductionRepository;
import app.l2nx.highfive.repository.residence.model.ManorProcurement;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.File;
import java.io.StringReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleManorManagerTest {
    private static final int CASTLE_ID = 3;
    private static final int CROP_ID = 20_000_070;
    private static final int SEED_ID = 20_000_071;
    private static final int MATURE_ID = 20_000_072;

    private static final ManorProcurement PROCURED = ManorProcurement.builder()
            .id(new ManorProcurement.Key(CASTLE_ID, CROP_ID, false))
            .amount(4)
            .startAmount(10)
            .price(100)
            .rewardType(1)
            .build();

    private final CastleManorProcurementRepository procurements = mock(CastleManorProcurementRepository.class);
    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final Castle castle = mock(Castle.class);
    private final ItemContainer warehouse = mock(ItemContainer.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final int[] manorTimes = new int[5];
    private boolean allowManor;
    private CastleManorManager manor;

    @BeforeEach
    void manorOfAnOwnedCastle() throws Exception {
        final Clan owner = mock(Clan.class);
        when(owner.getWarehouse()).thenReturn(warehouse);
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        when(castle.getOwner()).thenReturn(owner);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastles()).thenReturn(List.of(castle));
        bind(CastleManager.class, CastleManager::getInstance, castles);
        bind(ItemData.class, ItemData::getInstance, mock(ItemData.class));
        // Six of the ten crops the castle procures were sold: the clan gets them, the treasury the price of four.
        when(procurements.findAll()).thenReturn(List.of(PROCURED));

        allowManor = GeneralConfig.ALLOW_MANOR;
        GeneralConfig.ALLOW_MANOR = true;
        manorTimes[0] = GeneralConfig.ALT_MANOR_REFRESH_TIME;
        manorTimes[1] = GeneralConfig.ALT_MANOR_REFRESH_MIN;
        manorTimes[2] = GeneralConfig.ALT_MANOR_MAINTENANCE_MIN;
        manorTimes[3] = GeneralConfig.ALT_MANOR_APPROVE_TIME;
        manorTimes[4] = GeneralConfig.ALT_MANOR_APPROVE_MIN;
        // The clock starts at noon: the manor is approved, its period changes at 20:00.
        GeneralConfig.ALT_MANOR_REFRESH_TIME = 20;
        GeneralConfig.ALT_MANOR_REFRESH_MIN = 0;
        GeneralConfig.ALT_MANOR_MAINTENANCE_MIN = 6;
        GeneralConfig.ALT_MANOR_APPROVE_TIME = 4;
        GeneralConfig.ALT_MANOR_APPROVE_MIN = 30;
        manor = new CastleManorManager(mock(CastleManorProductionRepository.class), procurements, template);
        final Document seeds = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new StringReader("<list><castle id=\"" + CASTLE_ID + "\"><crop id=\""
                        + CROP_ID + "\" seedId=\"" + SEED_ID + "\" mature_Id=\"" + MATURE_ID
                        + "\" level=\"1\" reward1=\"1\" reward2=\"2\" alternative=\"false\" limit_crops=\"10\""
                        + " limit_seed=\"10\"/></castle></list>")));
        WorldLoopExtension.runInPass(() -> {
            manor.parseDocument(seeds, new File("test.xml"));
            manor.init();
        });
    }

    @AfterEach
    void tearDown() {
        GeneralConfig.ALLOW_MANOR = allowManor;
        GeneralConfig.ALT_MANOR_REFRESH_TIME = manorTimes[0];
        GeneralConfig.ALT_MANOR_REFRESH_MIN = manorTimes[1];
        GeneralConfig.ALT_MANOR_MAINTENANCE_MIN = manorTimes[2];
        GeneralConfig.ALT_MANOR_APPROVE_TIME = manorTimes[3];
        GeneralConfig.ALT_MANOR_APPROVE_MIN = manorTimes[4];
        bridges.forEach(MockedStatic::close);
    }

    @Nested
    class ChangeMode {
        @Test
        void changeMode_shouldDeliverTheCropsAndRefundTheTreasury_inOneMove() {
            final List<String> actual = new ArrayList<>();
            when(warehouse.addItem(ItemProcessType.REWARD, MATURE_ID, 5, null, null))
                    .thenAnswer(_ -> {
                        actual.add("crops delivered, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return null;
                    });
            when(castle.addToTreasuryNoTax(400)).thenAnswer(_ -> {
                actual.add("treasury refunded, moving "
                        + WorldPartition.writeBehind().isMoving());
                return true;
            });

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(actual).containsExactly("crops delivered, moving true", "treasury refunded, moving true");
        }

        @Test
        void changeMode_shouldCommitTheNewPeriodWithTheDeliveredCrops_inOneTransaction() {
            final List<String> actual = new ArrayList<>();
            final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
            when(transactions.getTransaction(any())).thenAnswer(_ -> {
                actual.add("begin");
                return mock(TransactionStatus.class);
            });
            doAnswer(_ -> actual.add("commit")).when(transactions).commit(any());
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));
            // The new write-behind knows no aggregate yet: the manor registers its castles again.
            WorldLoopExtension.runInPass(manor::init);
            when(warehouse.addItem(ItemProcessType.REWARD, MATURE_ID, 5, null, null))
                    .thenAnswer(_ -> {
                        WorldPartition.writeBehind().linkUnheld(List.of(), reconcile -> () -> {
                            actual.add("crops");
                            return () -> {};
                        });
                        return null;
                    });
            // The new period leaves the delivered procurement row behind.
            doAnswer(_ -> actual.add("manor")).when(template).deleteAll(any(Iterable.class));

            WorldLoopExtension.runInPass(manor::changeMode);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(actual).hasSize(4).startsWith("begin").endsWith("commit").contains("crops", "manor");
        }
    }

    @Nested
    class GetSeedsForCastle {
        @Test
        void getSeedsForCastle_shouldKeepTheFileOrder() throws Exception {
            final int castleId = 99;
            final StringBuilder xml = new StringBuilder("<list><castle id=\"" + castleId + "\">");
            final List<Integer> expected = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                final int seedId = 20_000_200 + (i * 3);
                expected.add(seedId);
                xml.append("<crop id=\"")
                        .append(seedId + 1)
                        .append("\" seedId=\"")
                        .append(seedId)
                        .append("\" mature_Id=\"")
                        .append(seedId + 2)
                        .append("\" level=\"1\" reward1=\"1\" reward2=\"2\" alternative=\"false\" limit_crops=\"10\"")
                        .append(" limit_seed=\"10\"/>");
            }
            final Document seeds = DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(new InputSource(
                            new StringReader(xml.append("</castle></list>").toString())));

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                manor.parseDocument(seeds, new File("test.xml"));
                return manor.getSeedsForCastle(castleId).stream()
                        .map(Seed::getSeedId)
                        .toList();
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class JoinMove {
        private final UUID manorId = AggregateIds.named(CastleManorAggregate.TYPE, CASTLE_ID);

        @Test
        void joinMove_shouldLinkTheCastlesManorToTheMove_whenCalledInsideOne() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    manor.joinMove(CASTLE_ID);
                });
                return WorldPartition.writeBehind().isLinked(manorId);
            });

            assertThat(actual).isTrue();
        }

        @Test
        void joinMove_shouldLeaveTheManorToItsWindow_whenCalledOutsideAMove() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manor.joinMove(CASTLE_ID);
                return WorldPartition.writeBehind().isLinked(manorId);
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class ProcurementRows {
        @Test
        void procurementRows_shouldHoldTheStockAsMemoryHoldsIt() {
            final List<ManorProcurement> actual = WorldLoopExtension.callInPass(() -> {
                manor.getCropProcure(CASTLE_ID, CROP_ID, false).decreaseAmount(1);
                return manor.procurementRows(CASTLE_ID);
            });

            assertThat(actual).containsExactly(PROCURED.toBuilder().amount(3).build());
        }
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }
}
