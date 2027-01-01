/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.minigame.LotteryRepository;
import app.l2nx.highfive.repository.minigame.model.Lottery;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

/** Each test begins on Monday, 5 January 2026, 12:00. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.LOTTERY")
class LotteryManagerTest {
    /** Days pass: the timers of one test would go on in the next. */
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final Instant SATURDAY = Instant.parse("2026-01-10T19:00:00Z");
    private static final Instant NEXT_SATURDAY = Instant.parse("2026-01-17T19:00:00Z");

    private final LotteryRepository stored = mock(LotteryRepository.class);
    private final LotteryManager manager = new LotteryManager(
            stored,
            mock(ItemRepository.class),
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
            mock(JdbcAggregateOperations.class));

    private void loadWithOneEndingAt(Instant end) {
        when(stored.findAll())
                .thenReturn(List.of(Lottery.builder().id(1).endsAt(end).build()));
        WorldLoopExtension.runInPass(manager::load);
    }

    /** The draw answers in a later pass, and the next lottery begins a minute after it. */
    private static void untilTheNextBegins() {
        WorldLoopExtension.passAfter(Duration.ZERO);
        WorldLoopExtension.passAfter(Duration.ofMinutes(1));
    }

    private List<Instant> ends() {
        return WorldLoopExtension.callInPass(
                () -> manager.lotteryRows().stream().map(Lottery::endsAt).toList());
    }

    @Nested
    class StartLottery {
        @Test
        @ResourceLock(Resources.LOCALE)
        void startLottery_shouldEndTheFirstOneNextSaturday_whereTheWeekBeginsWithSunday() {
            final Locale before = Locale.getDefault();
            Locale.setDefault(Locale.US);
            try {
                WorldLoopExtension.runInPass(manager::load);
            } finally {
                Locale.setDefault(before);
            }
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(ends()).containsExactly(SATURDAY);
            assertThat(WorldLoopExtension.<Boolean>callInPass(manager::isSellableTickets))
                    .isTrue();
        }

        @Test
        void startLottery_shouldDrawOnlyTheOverdueOne_whenTheServerWasDownForWeeks() {
            final Instant overdue = SATURDAY.minus(Duration.ofDays(35));
            loadWithOneEndingAt(overdue);

            for (int minute = 0; minute < 5; minute++) {
                untilTheNextBegins();
            }

            assertThat(ends()).containsExactly(overdue, SATURDAY);
        }

        @Test
        void startLottery_shouldEndAWeekLater_afterTheDrawOfSaturday() {
            loadWithOneEndingAt(SATURDAY);

            WorldLoopExtension.passAfter(Duration.between(WorldLoopExtension.WALL_START, SATURDAY));
            untilTheNextBegins();

            assertThat(ends()).containsExactly(SATURDAY, NEXT_SATURDAY);
        }

        @Test
        void startLottery_shouldKeepTheStoredEnd_whileALotteryIsUnderWay() {
            final Instant sunday = SATURDAY.plus(Duration.ofDays(1));
            loadWithOneEndingAt(sunday);

            assertThat(ends()).containsExactly(sunday);
            assertThat(WorldLoopExtension.<Long>callInPass(manager::getEndDate)).isEqualTo(sunday.toEpochMilli());
        }
    }
}
