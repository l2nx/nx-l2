/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.type.DerbyTrackZone;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.minigame.MonsterRaceManager.HistoryInfo;
import app.l2nx.highfive.minigame.repository.MonsterRaceBet;
import app.l2nx.highfive.minigame.repository.MonsterRaceBetRepository;
import app.l2nx.highfive.minigame.repository.MonsterRaceRepository;
import app.l2nx.highfive.minigame.repository.MonsterRaceResult;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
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

    @Nested
    class Race {
        private final DerbyTrackZone track = mock(DerbyTrackZone.class);
        private final MockedStatic<ZoneManager> zoneBridge = mockStatic(ZoneManager.class);
        private final MockedStatic<NpcData> npcBridge = mockStatic(NpcData.class);

        @BeforeEach
        void bringTheRunnersToTheTrack() {
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getAllZones(DerbyTrackZone.class)).thenReturn(List.of(track));
            zoneBridge.when(ZoneManager::getInstance).thenReturn(zones);

            new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
            final NpcTemplate runner =
                    new NpcTemplate(new StatSet(Map.of("id", 31_003, "baseHpMax", 1_000, "type", "Folk")));
            runner.setSkills(Map.of());
            runner.setParameters(new StatSet());
            final NpcData npcs = mock(NpcData.class);
            when(npcs.getTemplate(anyInt())).thenReturn(runner);
            npcBridge.when(NpcData::getInstance).thenReturn(npcs);
            manager.npcTemplates.addAll(Collections.nCopies(8, 31_003));
        }

        @AfterEach
        void close() {
            npcBridge.close();
            zoneBridge.close();
        }

        private void step(int second) {
            manager.finalCountdown = second;
            manager.new Announcement().run();
        }

        @Test
        void history_shouldNameARace_onlyWhenItIsOver() {
            when(bets.findAll())
                    .thenReturn(IntStream.rangeClosed(1, 8)
                            .mapToObj(lane -> new MonsterRaceBet(lane, 1_000L))
                            .toList());
            WorldLoopExtension.runInPass(() -> {
                loadRaces(3);
                manager.loadBets();
                manager.calculateOdds();

                manager.newRace();
                manager.newSpeeds();

                assertThat(manager.getRecentHistory(7))
                        .extracting(HistoryInfo::getRaceId)
                        .containsExactly(3, 2, 1);
                assertThat(manager.getHistoryInfo(4)).isNull();
            });

            final HistoryInfo actual = WorldLoopExtension.callInPass(() -> {
                step(1115);
                return manager.getRecentHistory(7).getFirst();
            });

            assertThat(actual.getRaceId()).isEqualTo(4);
            assertThat(actual.getOddRate()).isEqualTo(5.6);
            assertThat(actual.getFirst()).isNotEqualTo(actual.getSecond());
            verify(track)
                    .tell(MessageShown.builder(
                                    MessageKey
                                            .FIRST_PRIZE_GOES_TO_THE_PLAYER_IN_LANE_S1_SECOND_PRIZE_GOES_TO_THE_PLAYER_IN_LANE_S2)
                            .number(actual.getFirst() + 1)
                            .number(actual.getSecond() + 1)
                            .build());
        }

        @Test
        void endOfTheSale_shouldNotBeCalledASale() {
            WorldLoopExtension.runInPass(() -> {
                loadRaces(3);
                manager.loadBets();
                step(900);
            });

            verify(track)
                    .tell(MessageShown.builder(MessageKey.TICKETS_SALES_ARE_CLOSED_FOR_MONSTER_RACE_S1_ODDS_ARE_POSTED)
                            .number(4)
                            .build());
            verifyNoMoreInteractions(track);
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
