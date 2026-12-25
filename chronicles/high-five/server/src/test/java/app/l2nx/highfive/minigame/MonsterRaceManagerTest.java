/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.managers.games.MonsterRaceManager.HistoryInfo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.minigame.MonsterRaceBetRepository;
import app.l2nx.highfive.repository.minigame.MonsterRaceRepository;
import app.l2nx.highfive.repository.minigame.model.MonsterRaceBet;
import app.l2nx.highfive.repository.minigame.model.MonsterRaceResult;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MonsterRaceManagerTest {
    private final MonsterRaceRepository races = mock(MonsterRaceRepository.class);
    private final MonsterRaceBetRepository bets = mock(MonsterRaceBetRepository.class);
    private final List<Runnable> offLoop = new ArrayList<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final MonsterRaceManager manager = new MonsterRaceManager(
            races, bets, new BackgroundQueries(offLoop::add, scheduler), mock(JdbcAggregateOperations.class));

    @Nested
    class LoadBets {
        @Test
        void loadBets_shouldGiveEveryLaneAnOdd_whenOnlySomeLanesHaveStoredBets() {
            when(bets.findAll()).thenReturn(List.of(new MonsterRaceBet(3, 1_000L)));

            final List<Double> actual = WorldLoopExtension.callInPass(() -> {
                manager.loadBets();
                manager.calculateOdds();
                return manager.getOdds();
            });

            assertThat(actual).containsExactly(0D, 0D, 1.25, 0D, 0D, 0D, 0D, 0D);
        }
    }

    @Nested
    class GetOdds {
        @Test
        void getOdds_shouldReturnACopy_whenOddsAreRecalculatedAfterwards() {
            when(bets.findAll()).thenReturn(List.of(new MonsterRaceBet(3, 1_000L)));

            final List<Double> actual = WorldLoopExtension.callInPass(() -> {
                manager.loadBets();
                manager.calculateOdds();
                final List<Double> odds = manager.getOdds();
                manager.setBetOnLane(1, 1_000L);
                manager.calculateOdds();
                return odds;
            });

            assertThat(actual).containsExactly(0D, 0D, 1.25, 0D, 0D, 0D, 0D, 0D);
        }
    }

    @Nested
    class SaveHistory {
        @Test
        void saveHistory_shouldWriteTheResultOffTheLoop() {
            final HistoryInfo race = new HistoryInfo(4, 2, 5, 1.5);

            WorldLoopExtension.runInPass(() -> manager.saveHistory(race));
            verify(races, never()).saveResult(any());

            offLoop.forEach(Runnable::run);

            verify(races).saveResult(new MonsterRaceResult(4, 2, 5, 1.5));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("failures")
        void saveHistory_shouldWriteTheResultAgain_unlessTheDatabaseRefusedIt(
                RuntimeException failure, int expectedWrites) {
            // A retry runs as soon as it is scheduled.
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
                offLoop.add(call.getArgument(0));
                return null;
            });
            doThrow(failure).doNothing().when(races).saveResult(any());

            WorldLoopExtension.runInPass(() -> manager.saveHistory(new HistoryInfo(4, 2, 5, 1.5)));
            while (!offLoop.isEmpty()) {
                offLoop.removeFirst().run();
            }

            verify(races, times(expectedWrites)).saveResult(new MonsterRaceResult(4, 2, 5, 1.5));
        }

        static Stream<Arguments> failures() {
            return Stream.of(
                    Arguments.of(
                            Named.of("a failed write", new DataAccessResourceFailureException("database down")), 2),
                    Arguments.of(Named.of("a refused write", new DataIntegrityViolationException("refused")), 1));
        }
    }

    @Nested
    class GetHistoryInfo {
        @ParameterizedTest(name = "race {0} -> {1}")
        @CsvSource({"1, 1", "3, 3", "0, ", "4, "})
        void getHistoryInfo_shouldFindTheRace_whenItWasRun(int raceId, Integer expected) {
            final HistoryInfo actual = WorldLoopExtension.callInPass(() -> {
                loadRaces(3);
                return manager.getHistoryInfo(raceId);
            });

            assertThat(actual == null ? null : actual.getRaceId()).isEqualTo(expected);
        }
    }

    @Nested
    class GetRecentHistory {
        @Test
        void getRecentHistory_shouldReturnTheLastRacesNewestFirst() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                loadRaces(9);
                return manager.getRecentHistory(7).stream()
                        .map(HistoryInfo::getRaceId)
                        .toList();
            });

            assertThat(actual).containsExactly(9, 8, 7, 6, 5, 4, 3);
        }
    }

    private void loadRaces(int count) {
        when(races.findResults())
                .thenReturn(IntStream.rangeClosed(1, count)
                        .mapToObj(id -> new MonsterRaceResult(id, 0, 1, 1.5))
                        .toList());
        manager.loadHistory();
    }
}
