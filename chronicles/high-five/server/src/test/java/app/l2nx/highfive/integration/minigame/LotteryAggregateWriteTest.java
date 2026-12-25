/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.games.LotteryAggregate;
import app.l2nx.highfive.managers.games.LotteryManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.LotteryTicket;
import app.l2nx.highfive.repository.minigame.LotteryRepository;
import app.l2nx.highfive.repository.minigame.model.Lottery;
import app.l2nx.highfive.repository.pet.PetRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

/** The lotteries: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
class LotteryAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID LOTTERY_ID = AggregateIds.named(LotteryAggregate.TYPE);
    private static final Duration UNTIL_THE_DRAW = Duration.ofDays(1);

    private final LotteryRepository lotteryRows = DATA.repository(LotteryRepository.class);
    private final ItemRepository itemRows = spy(new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            DATA.template(),
            new PetRepository(JDBC, registry)));
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    // Retries of a failed read, as the scheduler would run them after their pause.
    private final List<Runnable> retries = new ArrayList<>();
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private boolean lotteryAllowed;
    private LotteryManager manager;

    @BeforeEach
    void storeLotteries(ManualGameClock clock) {
        lotteryAllowed = GeneralConfig.ALLOW_LOTTERY;
        GeneralConfig.ALLOW_LOTTERY = true;
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM lotteries").update();
        JDBC.sql("""
            INSERT INTO lotteries (
                id, ends_at, prize_pool, next_prize_pool, finished, winning_mask1, winning_mask2, first_prize,
                second_prize, third_prize)
            VALUES (3, '2025-12-28T19:00:00Z', 500, 400, true, 7, 0, 0, 0, 0),
                   (4, ?, 900, 900, false, NULL, NULL, NULL, NULL, NULL)\
            """)
                .param(clock.wallClock().instant().plus(UNTIL_THE_DRAW).atOffset(ZoneOffset.UTC))
                .update();
        manager = load();
    }

    @AfterEach
    void restoreConfig() {
        GeneralConfig.ALLOW_LOTTERY = lotteryAllowed;
    }

    private LotteryManager load() {
        final LotteryManager loaded = new LotteryManager(
                lotteryRows, itemRows, new BackgroundQueries(Runnable::run, scheduler), DATA.template());
        WorldLoopExtension.runInPass(loaded::load);
        return loaded;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(LOTTERY_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        assertThat(lotteryRows.findAll())
                .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::lotteryRows));
    }

    @Nested
    class Draw {
        private static final int NUMBERS = 20;

        private final float five = GeneralConfig.ALT_LOTTERY_5_NUMBER_RATE;
        private final float four = GeneralConfig.ALT_LOTTERY_4_NUMBER_RATE;
        private final float three = GeneralConfig.ALT_LOTTERY_3_NUMBER_RATE;
        private final long fewer = GeneralConfig.ALT_LOTTERY_2_AND_1_NUMBER_PRIZE;

        @AfterEach
        void restoreThePrizes() {
            GeneralConfig.ALT_LOTTERY_5_NUMBER_RATE = five;
            GeneralConfig.ALT_LOTTERY_4_NUMBER_RATE = four;
            GeneralConfig.ALT_LOTTERY_3_NUMBER_RATE = three;
            GeneralConfig.ALT_LOTTERY_2_AND_1_NUMBER_PRIZE = fewer;
        }

        /** Every ticket there can be, so whatever is drawn has the same winners: 1, 75, 1,050 and 11,375. */
        @ParameterizedTest(name = "shares {0}, {1} and {2}, {3} for fewer")
        @CsvSource({"0.6, 0.2, 0.2, 200", "0.5, 0.25, 0.125, 200", "0, 0, 1, 0", "0, 0, 0, 200"})
        void finish_shouldLeaveInThePot_whatTheWinnersDoNotGet(float five, float four, float three, long fewer) {
            GeneralConfig.ALT_LOTTERY_5_NUMBER_RATE = five;
            GeneralConfig.ALT_LOTTERY_4_NUMBER_RATE = four;
            GeneralConfig.ALT_LOTTERY_3_NUMBER_RATE = three;
            GeneralConfig.ALT_LOTTERY_2_AND_1_NUMBER_PRIZE = fewer;
            final List<LotteryTicket> tickets = everyTicket();
            doReturn(tickets).when(itemRows).findLotteryTickets(anyInt(), anyInt());
            final int draw = WorldLoopExtension.callInPass(manager::getId);
            final long pot = WorldLoopExtension.callInPass(() -> {
                manager.increasePrize(tickets.size() * 2_000L);
                return manager.getPrize();
            });

            WorldLoopExtension.passAfter(UNTIL_THE_DRAW);

            final long paid = WorldLoopExtension.callInPass(() -> tickets.stream()
                    .mapToLong(ticket -> manager.checkTicket(draw, ticket.enchantLevel(), ticket.customType2())[1])
                    .sum());
            final Lottery drawn = WorldLoopExtension.callInPass(manager::lotteryRows).stream()
                    .filter(lottery -> lottery.id() == draw)
                    .findFirst()
                    .orElseThrow();
            assertThat(drawn.finished()).isTrue();
            assertThat(paid).isPositive().isLessThanOrEqualTo(pot);
            assertThat(drawn.nextPrizePool()).isEqualTo(pot - paid);
        }

        private static List<LotteryTicket> everyTicket() {
            return IntStream.range(0, 1 << NUMBERS)
                    .filter(marked -> Integer.bitCount(marked) == 5)
                    .mapToObj(marked -> new LotteryTicket(marked & 0xFFFF, marked >> 16))
                    .toList();
        }
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheLotteriesAsMemoryHoldsThem(Consumer<LotteryAggregateWriteTest> change) {
            change.accept(LotteryAggregateWriteTest.this);

            save();

            assertStoredAsMemoryHolds();
        }

        static Stream<Named<Consumer<LotteryAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "update: a ticket bought",
                            t -> WorldLoopExtension.runInPass(() -> t.manager.increasePrize(100))),
                    Named.of("update: the draw", t -> WorldLoopExtension.passAfter(UNTIL_THE_DRAW)),
                    Named.of("insert: the next lottery", t -> {
                        WorldLoopExtension.passAfter(UNTIL_THE_DRAW);
                        WorldLoopExtension.passAfter(Duration.ofMinutes(2));
                    }));
        }

        @Test
        void save_shouldInsertTheFirstLottery_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM lotteries").update();
            manager = load();

            save();

            assertStoredAsMemoryHolds();
            assertThat(lotteryRows.findAll()).hasSize(1);
        }

        @Test
        void save_shouldStoreTheDraw_whenTheTicketReadAnswersOnlyOnARetry() {
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
                retries.add(call.getArgument(0));
                return null;
            });
            doThrow(new IllegalStateException("database down"))
                    .doCallRealMethod()
                    .when(itemRows)
                    .findLotteryTickets(anyInt(), anyInt());
            WorldLoopExtension.passAfter(UNTIL_THE_DRAW);

            retries.removeFirst().run();
            WorldLoopExtension.passAfter(Duration.ZERO);
            save();

            assertThat(lotteryRows.findAll()).filteredOn(Lottery::finished).hasSize(2);
            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(LOTTERY_ID));

            assertThat(actual).isFalse();
        }
    }
}
