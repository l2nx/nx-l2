/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.manor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.aggregate.UnheldRow;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.manor.repository.CastleManorProcurementRepository;
import app.l2nx.highfive.manor.repository.CastleManorProductionRepository;
import app.l2nx.highfive.manor.repository.ManorProcurement;
import app.l2nx.highfive.manor.repository.ManorProduction;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.CastleAggregate;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.logging.RecordedLogs;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.File;
import java.io.StringReader;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.TransactionSystemException;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.RATES")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.MANOR")
class CastleManorManagerTest {
    // A loop per test: a start leaves its timer and a save may leave its retry behind.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int CASTLE_ID = 3;
    private static final int OTHER_CASTLE_ID = 4;
    private static final int CROP_ID = 20_000_070;
    private static final int SEED_ID = 20_000_071;
    private static final int MATURE_ID = 20_000_072;
    private static final int OTHER_CROP_ID = 20_000_080;
    private static final int OTHER_SEED_ID = 20_000_081;

    private static final UUID CASTLE_AGGREGATE_ID = AggregateIds.named(CastleAggregate.TYPE, CASTLE_ID);

    private static final ManorProcurement PROCURED = ManorProcurement.builder()
            .id(new ManorProcurement.Key(CASTLE_ID, CROP_ID, false))
            .amount(4)
            .startAmount(10)
            .price(100)
            .rewardType(1)
            .build();
    private static final ManorProcurement PLANNED = ManorProcurement.builder()
            .id(new ManorProcurement.Key(CASTLE_ID, CROP_ID, true))
            .amount(10)
            .startAmount(10)
            .price(50)
            .rewardType(1)
            .build();

    private static final Instant LAST_CHANGE = Instant.parse("2026-01-04T20:00:00Z");
    private static final Instant NEXT_CHANGE = Instant.parse("2026-01-05T20:00:00Z");

    private static final MessageKey NO_FUNDS =
            MessageKey.YOU_DO_NOT_HAVE_ENOUGH_FUNDS_IN_THE_CLAN_WAREHOUSE_FOR_THE_MANOR_TO_OPERATE;

    private final CastleManorProcurementRepository procurements = mock(CastleManorProcurementRepository.class);
    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final Castle castle = mock(Castle.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final ItemContainer warehouse = mock(ItemContainer.class);
    private final Player leader = mock(Player.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private long treasury;
    private Instant periodStartedAt = LAST_CHANGE;
    /** The clock starts at noon: the manor is approved, its period changes at 20:00. */
    private final ChangedSetting<ManorSettings> manorSettings = ChangedSetting.of(GameSettings.MANOR);

    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
    private CastleManorManager manor;

    @BeforeEach
    void manorOfAnOwnedCastle() throws Exception {
        final Clan owner = mock(Clan.class);
        when(owner.getWarehouse()).thenReturn(warehouse);
        when(warehouse.validateCapacity(anyLong())).thenReturn(true);
        final ClanMember leadingMember = mock(ClanMember.class);
        when(leadingMember.isOnline()).thenReturn(true);
        when(leadingMember.getPlayer()).thenReturn(leader);
        when(owner.getLeader()).thenReturn(leadingMember);
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        when(castle.getOwner()).thenReturn(owner);
        when(castle.getTreasury()).thenAnswer(_ -> treasury);
        doAnswer(call -> treasury += call.<Long>getArgument(0)).when(castle).deposit(anyLong());
        when(castle.withdraw(anyLong())).thenAnswer(call -> {
            final long amount = call.getArgument(0);
            if (treasury < amount) {
                return false;
            }

            treasury -= amount;
            return true;
        });
        when(castle.getManorPeriodStartedAt()).thenAnswer(_ -> periodStartedAt);
        doAnswer(call -> {
                    periodStartedAt = call.getArgument(0);
                    WorldPartition.writeBehind().join(CASTLE_AGGREGATE_ID);
                    return null;
                })
                .when(castle)
                .setManorPeriodStartedAt(any());
        when(castles.getCastles()).thenReturn(List.of(castle));
        when(template.insertAll(any())).thenAnswer(call -> call.getArgument(0));
        final DataAccessStrategy updates = mock(DataAccessStrategy.class);
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
        bind(CastleManager.class, CastleManager::getInstance, castles);
        final ItemData itemData = mock(ItemData.class);
        final ItemTemplate matureCrop = mock(ItemTemplate.class);
        when(matureCrop.isStackable()).thenReturn(true);
        when(itemData.getTemplate(MATURE_ID)).thenReturn(matureCrop);
        bind(ItemData.class, ItemData::getInstance, itemData);
        // Six of the ten crops the castle procures were sold: the clan gets them, the treasury the price of four.
        when(procurements.findAll()).thenReturn(List.of(PROCURED));

        final Document seeds = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new InputSource(new StringReader("""
                        <list>
                            <castle id="%d">
                                <crop id="%d" seedId="%d" mature_Id="%d" level="1" reward1="1" reward2="2"
                                        alternative="false" limit_crops="10" limit_seed="10"/>
                            </castle>
                            <castle id="%d">
                                <crop id="%d" seedId="%d" mature_Id="20000082" level="1" reward1="1" reward2="2"
                                        alternative="false" limit_crops="10" limit_seed="10"/>
                            </castle>
                        </list>
                        """.formatted(
                        CASTLE_ID, CROP_ID, SEED_ID, MATURE_ID, OTHER_CASTLE_ID, OTHER_CROP_ID, OTHER_SEED_ID))));
        manor = new CastleManorManager(mock(CastleManorProductionRepository.class), procurements, template) {
            @Override
            public void parseDatapackFile(String path) {
                parseDocument(seeds, new File(path));
            }
        };
        WorldLoopExtension.runInPass(manor::init);
    }

    @AfterEach
    void tearDown() {
        manorSettings.close();
        rateSettings.close();
        bridges.forEach(MockedStatic::close);
    }

    @Nested
    class ChangeMode {
        @Test
        void changeMode_shouldDeliverRefundAndPayTheNewPeriod_inOneMove() {
            restart(PROCURED, PLANNED);
            treasury = 1_000;
            final List<String> actual = new ArrayList<>();
            when(warehouse.addItem(ItemProcessType.REWARD, MATURE_ID, 5, null, null))
                    .thenAnswer(_ -> {
                        actual.add("crops delivered, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return null;
                    });
            doAnswer(_ -> actual.add("treasury refunded, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .deposit(400);
            when(castle.withdraw(500)).thenAnswer(_ -> {
                actual.add("period paid, moving " + WorldPartition.writeBehind().isMoving());
                return true;
            });

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(actual)
                    .containsExactly(
                            "crops delivered, moving true",
                            "treasury refunded, moving true",
                            "period paid, moving true");
            assertThat(periodStartedAt).isEqualTo(NEXT_CHANGE);
        }

        /** Nine tenths of one crop are no whole one. */
        @ParameterizedTest(name = "a roll of {0}: {1} crops")
        @CsvSource({"89, 1", "90, 0"})
        void changeMode_shouldDeliverASingleCrop_inNinetyOfAHundredCases(int roll, int delivered) {
            restart(PROCURED.toBuilder().amount(9).build());
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(100)).thenReturn(roll);

            try (FixedClockBinding _ =
                    FixedClockBinding.bind(new ManualGameClock(NEXT_CHANGE, ZoneOffset.UTC), () -> dice)) {
                WorldLoopExtension.runInPass(manor::changeMode);
            }

            verify(warehouse, times(delivered)).addItem(ItemProcessType.REWARD, MATURE_ID, 1, null, null);
        }

        @Test
        void changeMode_shouldCommitTheNewPeriodWithTheDeliveredCrops_inOneTransaction() {
            final List<String> actual = new ArrayList<>();
            final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
            doAnswer(_ -> actual.add("commit")).when(transactions).commit(any());
            recordTransactions(actual, transactions);

            WorldLoopExtension.runInPass(manor::changeMode);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(actual).hasSize(5).startsWith("begin").endsWith("commit").contains("crops", "manor", "castle");
        }

        @Test
        void changeMode_shouldWriteTheWholeChangeAgain_whenItsSaveFailed() {
            final List<String> actual = new ArrayList<>();
            final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
            doThrow(new TransactionSystemException("connection lost"))
                    .doAnswer(_ -> actual.add("commit"))
                    .when(transactions)
                    .commit(any());
            when(procurements.findAllByCastleId(CASTLE_ID)).thenReturn(List.of(PROCURED));
            recordTransactions(actual, transactions);

            WorldLoopExtension.runInPass(manor::changeMode);
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));

            assertThat(actual).hasSize(9);
            assertThat(actual.subList(0, 4)).startsWith("begin").contains("crops", "manor", "castle");
            assertThat(actual.subList(4, 9))
                    .startsWith("begin")
                    .endsWith("commit")
                    .contains("crops", "manor", "castle");
        }

        @Test
        void changeMode_shouldStartWithoutAManor_whenTheTreasuryIsShort() {
            restart(PROCURED, PLANNED);
            treasury = 99;

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(crops(false)).isEmpty();
            assertThat(crops(true)).isEmpty();
            assertThat(treasury).as("the refund of four crops only").isEqualTo(499);
            verify(leader).tell(NO_FUNDS);
        }

        @Test
        void changeMode_shouldLeaveTheNextPlanAtItsFullAmount_whenTheCurrentPeriodTrades() {
            restart(PROCURED, PLANNED);
            treasury = 1_000;
            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                manor.setNextSeedProduction(List.of(new SeedProduction(SEED_ID, 8, 1, 8)), CASTLE_ID);
                manor.changeMode();
                manor.getCropProcure(CASTLE_ID, CROP_ID, false).decreaseAmount(3);
                manor.getSeedProduct(CASTLE_ID, SEED_ID, false).decreaseAmount(4);
                return List.of(
                        manor.getCropProcure(CASTLE_ID, CROP_ID, false).getAmount(),
                        manor.getCropProcure(CASTLE_ID, CROP_ID, true).getAmount(),
                        manor.getSeedProduct(CASTLE_ID, SEED_ID, false).getAmount(),
                        manor.getSeedProduct(CASTLE_ID, SEED_ID, true).getAmount());
            });

            assertThat(actual).containsExactly(7L, 10L, 4L, 8L);
        }

        @Test
        void changeMode_shouldOnlyTakeTheMoment_whenTheCastleHasNoOwner() {
            when(castle.getOwner()).thenReturn(null);

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(periodStartedAt).isEqualTo(NEXT_CHANGE);
            assertThat(treasury).isZero();
        }

        @Test
        void changeMode_shouldChangeTheOtherCastles_whenOneFails() {
            final Castle failing = mock(Castle.class);
            when(failing.getResidenceId()).thenReturn(OTHER_CASTLE_ID);
            when(failing.getManorPeriodStartedAt()).thenReturn(LAST_CHANGE);
            when(failing.getOwner()).thenThrow(new IllegalStateException("broken castle"));
            when(castles.getCastles()).thenReturn(List.of(failing, castle));
            restart(PROCURED);

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(periodStartedAt).isEqualTo(NEXT_CHANGE);
            assertThat(treasury).isEqualTo(400);
        }

        @Test
        void changeMode_shouldEndAnEmptyMaintenanceAtOnce_whenTheTimerFiresLate() {
            manorSettings.to("maintenance=0s");

            try (FixedClockBinding _ = clockAt(NEXT_CHANGE.plusMillis(5), ZoneOffset.UTC)) {
                WorldLoopExtension.runInPass(manor::changeMode);
            }

            final List<String> actual =
                    WorldLoopExtension.callInPass(() -> List.of(manor.getCurrentModeName(), manor.getNextModeChange()));
            assertThat(actual).containsExactly("MAINTENANCE", "05/01 20:00:00");
        }

        @Test
        void changeMode_shouldLogWhatIsLeftToSettleAndNotRepeatIt_whenAChangeStopsHalfway() {
            restart(PROCURED, PLANNED);
            treasury = 1_000;
            when(warehouse.addItem(any(), anyInt(), anyLong(), any(), any()))
                    .thenThrow(new IllegalStateException("broken warehouse"));
            final RecordedLogs logs = RecordedLogs.of(CastleManorManager.class);

            try {
                WorldLoopExtension.runInPass(manor::changeMode);
            } finally {
                logs.close();
            }

            assertThat(logs.events().getFirst().getFormattedMessage())
                    .contains(
                            "Castle " + CASTLE_ID,
                            NEXT_CHANGE.toString(),
                            "crop " + CROP_ID + ": 6 bought of 10",
                            "refund: 400 adena",
                            "new period: 500 adena",
                            "1000 before, 1000 now");
            assertThat(periodStartedAt).isEqualTo(NEXT_CHANGE);
        }
    }

    @Nested
    class Approval {
        @BeforeEach
        void startBeforeTheApproval() {
            manorSettings.to("approved-at=13:30");
            restart(PROCURED, PLANNED);
        }

        @ParameterizedTest(name = "treasury {0}, room in the warehouse {1}")
        @CsvSource({"99, true", "1000, false"})
        void changeMode_shouldDropThePlanAndTellTheLeader_whenMoneyOrRoomIsShort(long money, boolean room) {
            treasury = money;
            when(warehouse.validateCapacity(1)).thenReturn(room);

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(crops(true)).isEmpty();
            assertThat(treasury).isEqualTo(money);
            verify(leader).tell(NO_FUNDS);
        }

        @Test
        void changeMode_shouldKeepThePlanAndTakeNoMoney_whenTheRefundToComeCoversTheRest() {
            treasury = 100;

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(crops(true)).containsExactly(CROP_ID);
            assertThat(treasury).isEqualTo(100);
            verify(leader, never()).tell(NO_FUNDS);
        }

        @Test
        void changeMode_shouldKeepThePlan_whenAFullWarehouseAlreadyHoldsTheCrop() {
            treasury = 1_000;
            when(warehouse.getAllItemsByItemId(MATURE_ID)).thenReturn(List.of(mock(Item.class)));
            when(warehouse.validateCapacity(anyLong())).thenReturn(false);

            WorldLoopExtension.runInPass(manor::changeMode);

            assertThat(crops(true)).containsExactly(CROP_ID);
        }

        @Test
        void changeMode_shouldTellNobody_whenThereIsNoPlan() {
            restart(PROCURED);
            when(warehouse.validateCapacity(anyLong())).thenReturn(false);

            WorldLoopExtension.runInPass(manor::changeMode);

            verify(leader, never()).tell(NO_FUNDS);
        }
    }

    @Nested
    class Init {
        @Test
        void init_shouldChangeThePeriodOnce_whenSeveralDaysWereMissed() {
            treasury = 1_000;
            periodStartedAt = LAST_CHANGE.minus(Duration.ofDays(3));

            restart(PROCURED, PLANNED);

            assertThat(treasury).as("one refund, one payment").isEqualTo(900);
            assertThat(periodStartedAt).isEqualTo(LAST_CHANGE);
        }

        @Test
        void init_shouldTakeTheLastMomentWithoutAChange_whenTheCastleNeverHadAPeriod() {
            treasury = 1_000;
            periodStartedAt = null;

            restart(PROCURED, PLANNED);

            assertThat(treasury).isEqualTo(1_000);
            assertThat(periodStartedAt).isEqualTo(LAST_CHANGE);
        }

        @Test
        void init_shouldNotRepeatTheChange_whenTheTimerMadeItAtTheSameMoment() {
            WorldLoopExtension.runInPass(manor::changeMode);
            treasury = 1_000;

            try (FixedClockBinding _ = clockAt(NEXT_CHANGE, ZoneOffset.UTC)) {
                restart(PROCURED, PLANNED);
            }

            assertThat(treasury).isEqualTo(1_000);
        }

        @Test
        void init_shouldChangeThePeriod_whenTheStartCrossesTheRefresh() {
            final ManualGameClock clock = new ManualGameClock(NEXT_CHANGE.minusSeconds(1), ZoneOffset.UTC);
            when(castle.getManorPeriodStartedAt()).thenAnswer(_ -> {
                if (clock.wallMillis() < NEXT_CHANGE.toEpochMilli()) {
                    clock.advanceWall(Duration.ofSeconds(2));
                }
                return periodStartedAt;
            });

            try (FixedClockBinding _ = bind(clock)) {
                restart(PROCURED);
                WorldLoopExtension.runInPass(manor::changeMode);
            }

            assertThat(periodStartedAt).isEqualTo(NEXT_CHANGE);
            assertThat(treasury).isEqualTo(400);
        }

        // The refresh at 02:30 falls into the hour the clocks skip in spring and repeat in autumn.
        @ParameterizedTest(name = "refresh at {0}")
        @ValueSource(strings = {"2026-03-29T01:30:00Z", "2026-10-25T00:30:00Z"})
        void init_shouldReadTheMomentTheTimerUsed_onADaylightSavingDay(Instant refresh) {
            final ZoneId warsaw = ZoneId.of("Europe/Warsaw");
            manorSettings.to("changes-at=02:30");
            periodStartedAt = refresh.minus(Duration.ofDays(1));

            try (FixedClockBinding _ = clockAt(refresh.minus(Duration.ofHours(12)), warsaw)) {
                restart(PROCURED);
                WorldLoopExtension.runInPass(manor::changeMode);
            }
            final Instant timed = periodStartedAt;
            try (FixedClockBinding _ = clockAt(refresh.plus(Duration.ofHours(2)), warsaw)) {
                restart(PROCURED);
            }

            assertThat(List.of(timed, periodStartedAt)).containsExactly(refresh, refresh);
            assertThat(treasury).as("one refund").isEqualTo(400);
        }

        @ParameterizedTest(name = "{0}: {1} until {2}")
        @CsvSource({
            "2026-01-05T03:00:00Z, MODIFIABLE, 05/01 04:30:00",
            "2026-01-05T04:30:00Z, MODIFIABLE, 05/01 04:30:00",
            "2026-01-05T04:30:30Z, APPROVED, 05/01 20:00:00",
            "2026-01-05T12:00:00Z, APPROVED, 05/01 20:00:00",
            "2026-01-05T20:03:00Z, MAINTENANCE, 05/01 20:06:00",
            "2026-01-05T21:03:00Z, MODIFIABLE, 06/01 04:30:00"
        })
        void init_shouldTakeTheModeOfTheTimeOfDay(Instant start, String mode, String nextChange) {
            try (FixedClockBinding _ = clockAt(start, ZoneOffset.UTC)) {
                restart(PROCURED);
            }

            final List<String> actual =
                    WorldLoopExtension.callInPass(() -> List.of(manor.getCurrentModeName(), manor.getNextModeChange()));

            assertThat(actual).containsExactly(mode, nextChange);
        }
    }

    @Nested
    class SetNextPlan {
        @BeforeEach
        void storeAPlan() {
            restart(PROCURED, PLANNED);
            WorldLoopExtension.runInPass(
                    () -> manor.setNextSeedProduction(List.of(new SeedProduction(SEED_ID, 8, 1, 8)), CASTLE_ID));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedCrops")
        void setNextCropProcure_shouldKeepTheStoredPlan_whenTheListIsRefused(List<CropProcure> list) {
            final boolean actual = WorldLoopExtension.callInPass(() -> manor.setNextCropProcure(list, CASTLE_ID));

            assertThat(actual).isFalse();
            assertThat(WorldLoopExtension.callInPass(() -> manor.procurementRows(CASTLE_ID)))
                    .containsExactly(PROCURED, PLANNED);
        }

        static Stream<Named<List<CropProcure>>> refusedCrops() {
            return Stream.of(
                    Named.of(
                            "a crop named twice",
                            List.of(new CropProcure(CROP_ID, 1, 1, 1, 1), new CropProcure(CROP_ID, 2, 1, 2, 1))),
                    Named.of("an unknown crop", List.of(new CropProcure(1, 1, 1, 1, 1))),
                    Named.of("a crop of another castle", List.of(new CropProcure(OTHER_CROP_ID, 1, 1, 1, 1))),
                    Named.of("no amount", List.of(new CropProcure(CROP_ID, 0, 1, 0, 1))),
                    Named.of("an amount above the limit", List.of(new CropProcure(CROP_ID, 11, 1, 11, 1))),
                    Named.of("a price below the limit", List.of(new CropProcure(CROP_ID, 1, 1, 1, -1))),
                    Named.of("a price above the limit", List.of(new CropProcure(CROP_ID, 1, 1, 1, 11))),
                    Named.of("a reward kind of 0", List.of(new CropProcure(CROP_ID, 1, 0, 1, 1))),
                    Named.of("a reward kind of 3", List.of(new CropProcure(CROP_ID, 1, 3, 1, 1))));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedSeeds")
        void setNextSeedProduction_shouldKeepTheStoredPlan_whenTheListIsRefused(List<SeedProduction> list) {
            final boolean actual = WorldLoopExtension.callInPass(() -> manor.setNextSeedProduction(list, CASTLE_ID));

            assertThat(actual).isFalse();
            assertThat(WorldLoopExtension.callInPass(() -> manor.productionRows(CASTLE_ID)))
                    .extracting(ManorProduction::startAmount)
                    .containsExactly(8L);
        }

        static Stream<Named<List<SeedProduction>>> refusedSeeds() {
            return Stream.of(
                    Named.of(
                            "a seed named twice",
                            List.of(new SeedProduction(SEED_ID, 1, 1, 1), new SeedProduction(SEED_ID, 2, 1, 2))),
                    Named.of("an unknown seed", List.of(new SeedProduction(1, 1, 1, 1))),
                    Named.of("a seed of another castle", List.of(new SeedProduction(OTHER_SEED_ID, 1, 1, 1))),
                    Named.of("no amount", List.of(new SeedProduction(SEED_ID, 0, 1, 0))),
                    Named.of("an amount above the limit", List.of(new SeedProduction(SEED_ID, 11, 1, 11))),
                    Named.of("a price below the limit", List.of(new SeedProduction(SEED_ID, 1, -1, 1))),
                    Named.of("a price above the limit", List.of(new SeedProduction(SEED_ID, 1, 11, 1))));
        }

        @Test
        void setNextPlan_shouldStoreThePlan_whenItIsAtTheLimits() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> List.of(
                    manor.setNextCropProcure(List.of(new CropProcure(CROP_ID, 10, 2, 10, 10)), CASTLE_ID),
                    manor.setNextSeedProduction(List.of(new SeedProduction(SEED_ID, 10, 10, 10)), CASTLE_ID),
                    manor.getCropProcure(CASTLE_ID, CROP_ID, true).getPrice(),
                    manor.getSeedProduct(CASTLE_ID, SEED_ID, true).getStartAmount()));

            assertThat(actual).containsExactly(true, true, 10L, 10L);
        }
    }

    /** A server that has started without the manor has none, also once the setting is turned on. */
    @Test
    void castleWithoutAManor_shouldSellAndBuyNothing() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(manor.getSeedProduction(99, false)).isEmpty();
            assertThat(manor.getCropProcure(99, true)).isEmpty();
            assertThat(manor.getSeedProduct(99, SEED_ID, false)).isNull();
            assertThat(manor.getCropProcure(99, CROP_ID, false)).isNull();
            assertThat(manor.getManorCost(99, false)).isZero();
        });
    }

    @Nested
    class ResetManorData {
        /** A castle is taken away while its lord has a plan, and a plan comes in a list that takes no changes. */
        @Test
        void resetManorData_shouldForgetBothPeriods_afterThePlanOfALord() {
            WorldLoopExtension.runInPass(() -> {
                manor.setNextCropProcure(List.of(new CropProcure(CROP_ID, 10, 2, 10, 10)), CASTLE_ID);
                manor.setNextSeedProduction(List.of(new SeedProduction(SEED_ID, 10, 10, 10)), CASTLE_ID);

                manor.resetManorData(CASTLE_ID);

                assertThat(manor.getCropProcure(CASTLE_ID, false)).isEmpty();
                assertThat(manor.getCropProcure(CASTLE_ID, true)).isEmpty();
                assertThat(manor.getSeedProduction(CASTLE_ID, false)).isEmpty();
                assertThat(manor.getSeedProduction(CASTLE_ID, true)).isEmpty();
            });
        }
    }

    @Nested
    class ClearNextPlan {
        @Test
        void clearNextPlan_shouldLeaveTheRunningPeriod() {
            restart(PROCURED, PLANNED);

            WorldLoopExtension.runInPass(() -> manor.clearNextPlan(CASTLE_ID));

            assertThat(crops(true)).isEmpty();
            assertThat(crops(false)).containsExactly(CROP_ID);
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

    private static FixedClockBinding clockAt(Instant now, ZoneId zone) {
        return bind(new ManualGameClock(now, zone));
    }

    private static FixedClockBinding bind(ManualGameClock clock) {
        final Random random = new Random(ClockBridgeExtension.SEED);
        return FixedClockBinding.bind(clock, () -> random);
    }

    private void restart(ManorProcurement... stored) {
        when(procurements.findAll()).thenReturn(List.of(stored));
        WorldLoopExtension.runInPass(manor::init);
    }

    private List<Integer> crops(boolean nextPeriod) {
        return WorldLoopExtension.callInPass(() -> manor.getCropProcure(CASTLE_ID, nextPeriod).stream()
                .map(CropProcure::getId)
                .toList());
    }

    private void recordTransactions(List<String> actual, PlatformTransactionManager transactions) {
        when(transactions.getTransaction(any())).thenAnswer(_ -> {
            actual.add("begin");
            return mock(TransactionStatus.class);
        });
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(mock(JdbcTemplate.class), transactions, Runnable::run, new SimpleMeterRegistry()));
        WorldLoopExtension.runInPass(() -> {
            manor.init();
            WorldPartition.writeBehind()
                    .register(new CastleAggregate(
                            CASTLE_AGGREGATE_ID,
                            List.of(new AggregatePart<>(
                                    "castle_states",
                                    Map.of(CASTLE_ID, LAST_CHANGE),
                                    () -> Map.of(CASTLE_ID, periodStartedAt),
                                    new RecordingWriter(actual),
                                    _ -> Map.of(CASTLE_ID, LAST_CHANGE)))));
        });
        when(warehouse.addItem(ItemProcessType.REWARD, MATURE_ID, 5, null, null))
                .thenAnswer(_ -> {
                    WorldPartition.writeBehind().linkUnheld(List.of(), new UnheldRow() {
                        @Override
                        public UUID id() {
                            return UUID.randomUUID();
                        }

                        @Override
                        public Write freeze(boolean reconcile) {
                            return () -> {
                                actual.add("crops");
                                return () -> {};
                            };
                        }
                    });
                    return null;
                });
        doAnswer(_ -> actual.add("manor")).when(template).deleteAll(any(Iterable.class));
    }

    private record RecordingWriter(List<String> actual) implements PartWriter<Instant> {
        @Override
        public List<Instant> insert(List<Instant> rows) {
            return update(rows);
        }

        @Override
        public List<Instant> update(List<Instant> rows) {
            actual.add("castle");
            return rows;
        }

        @Override
        public void delete(Collection<Instant> rows) {}
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }
}
