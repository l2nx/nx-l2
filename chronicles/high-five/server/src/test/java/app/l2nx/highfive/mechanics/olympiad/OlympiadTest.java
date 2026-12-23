/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadFightRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadNobleSnapshotRepository;
import app.l2nx.highfive.repository.olympiad.OlympiadStatusRepository;
import app.l2nx.highfive.repository.olympiad.model.OlympiadFight;
import app.l2nx.highfive.repository.olympiad.model.OlympiadNoble;
import app.l2nx.highfive.repository.olympiad.model.OlympiadNobleSnapshot;
import app.l2nx.highfive.repository.olympiad.model.OlympiadPeriod;
import app.l2nx.highfive.repository.olympiad.model.OlympiadStatus;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OlympiadConfig")
class OlympiadTest {
    private static final int DUELIST = 88;
    private static final int OTHER_CLASS = 92;
    private static final int MIN_MATCHES = 5;

    private final OlympiadStatusRepository statuses = mock(OlympiadStatusRepository.class);
    private final OlympiadNobleRepository nobles = mock(OlympiadNobleRepository.class);
    private final OlympiadNobleSnapshotRepository snapshots = mock(OlympiadNobleSnapshotRepository.class);
    private final IdManager ids = mock(IdManager.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final OlympiadFightRepository fights = mock(OlympiadFightRepository.class);
    private final CharacterVariableRepository variables = mock(CharacterVariableRepository.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    // Retries of a failed write, as the scheduler would run them after their pause.
    private final List<Runnable> retries = new ArrayList<>();
    private final Olympiad olympiad = new Olympiad(
            statuses,
            nobles,
            snapshots,
            fights,
            variables,
            new BackgroundQueries(Runnable::run, scheduler),
            mock(JdbcAggregateOperations.class));

    private boolean olympiadEnabled;
    private boolean monthlyWinners;
    private int minMatches;
    private int maxPoints;

    @BeforeEach
    void bindStatics() {
        olympiadEnabled = OlympiadConfig.OLYMPIAD_ENABLED;
        monthlyWinners = OlympiadConfig.OLYMPIAD_SHOW_MONTHLY_WINNERS;
        minMatches = OlympiadConfig.OLYMPIAD_MIN_MATCHES;
        maxPoints = OlympiadConfig.OLYMPIAD_MAX_POINTS;
        OlympiadConfig.OLYMPIAD_ENABLED = true;
        OlympiadConfig.OLYMPIAD_MIN_MATCHES = MIN_MATCHES;
        bind(IdManager.class, IdManager::getInstance, ids);
        when(ids.findId(anyInt())).thenAnswer(call -> Optional.of(new UUID(0, call.<Integer>getArgument(0))));
        when(ids.handleOf(any()))
                .thenAnswer(call -> (int) call.<UUID>getArgument(0).getLeastSignificantBits());
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(anyInt())).thenAnswer(call -> "noble" + call.getArgument(0));
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        bind(AntiFeedManager.class, AntiFeedManager::getInstance, mock(AntiFeedManager.class));
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        OlympiadConfig.OLYMPIAD_ENABLED = olympiadEnabled;
        OlympiadConfig.OLYMPIAD_SHOW_MONTHLY_WINNERS = monthlyWinners;
        OlympiadConfig.OLYMPIAD_MIN_MATCHES = minMatches;
        OlympiadConfig.OLYMPIAD_MAX_POINTS = maxPoints;
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void addNoble(int objectId, int classId, int points, int done, int won) {
        final StatSet stats = new StatSet();
        stats.set(Olympiad.CLASS_ID, classId);
        stats.set(Olympiad.CHAR_NAME, "noble" + objectId);
        stats.set(Olympiad.POINTS, points);
        stats.set(Olympiad.COMP_DONE, done);
        stats.set(Olympiad.COMP_WON, won);
        stats.set(Olympiad.COMP_LOST, 0);
        stats.set(Olympiad.COMP_DRAWN, 0);
        olympiad.addNobleStats(objectId, stats);
    }

    /** Ranked 3, 2, 1 by points, then matches, then wins; 4 has too few matches, 5 another class. */
    private void addRankedNobles() {
        addNoble(1, DUELIST, 50, 10, 5);
        addNoble(2, DUELIST, 50, 12, 3);
        addNoble(3, DUELIST, 60, 10, 1);
        addNoble(4, DUELIST, 100, MIN_MATCHES - 1, 4);
        addNoble(5, OTHER_CLASS, 90, 20, 9);
    }

    @Nested
    class SaveFight {
        @ParameterizedTest(name = "{0}")
        @MethodSource("failures")
        void saveFight_shouldWriteTheFightAgainUnderItsId_unlessTheDatabaseRefusedIt(
                RuntimeException failure, int expectedWrites) {
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
                retries.add(call.getArgument(0));
                return null;
            });
            final List<OlympiadFight> written = new ArrayList<>();
            doAnswer(call -> {
                        written.add(call.getArgument(0));
                        if (written.size() == 1) {
                            throw failure;
                        }
                        return null;
                    })
                    .when(fights)
                    .insert(any());
            final OlympiadFight fight = OlympiadFight.builder()
                    .id(EntityIds.next())
                    .firstObjectId(1)
                    .secondObjectId(2)
                    .startedAt(Instant.EPOCH)
                    .build();

            WorldLoopExtension.runInPass(() -> olympiad.saveFight(fight));
            while (!retries.isEmpty()) {
                retries.removeFirst().run();
            }

            assertThat(written).hasSize(expectedWrites).containsOnly(fight);
        }

        static Stream<Arguments> failures() {
            return Stream.of(
                    Arguments.of(
                            Named.of("a failed write", new DataAccessResourceFailureException("database down")), 2),
                    Arguments.of(Named.of("a refused write", new DataIntegrityViolationException("refused")), 1));
        }
    }

    @Nested
    class GetClassLeaderBoard {
        @ParameterizedTest(name = "monthly winners shown: {0}")
        @ValueSource(booleans = {false, true})
        void getClassLeaderBoard_shouldRankTheNoblesOfTheClass_byPointsThenMatchesThenWins(boolean monthly) {
            OlympiadConfig.OLYMPIAD_SHOW_MONTHLY_WINNERS = monthly;

            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                addRankedNobles();
                olympiad.updateMonthlyData();
                if (monthly) {
                    olympiad.deleteNobles();
                }
                return olympiad.getClassLeaderBoard(DUELIST);
            });

            assertThat(actual).containsExactly("noble3", "noble2", "noble1");
        }
    }

    @Nested
    class FindHeroCandidates {
        @Test
        void findHeroCandidates_shouldTakeTheBestNobleOfEachClassWithAWin() {
            final Map<Integer, Integer> actual = WorldLoopExtension.callInPass(() -> {
                addRankedNobles();
                addNoble(6, DUELIST, 70, 10, 0);
                return olympiad.findHeroCandidates();
            });

            assertThat(actual).containsOnly(Map.entry(DUELIST, 3), Map.entry(OTHER_CLASS, 5));
        }
    }

    @Nested
    class SortHerosToBe {
        @Test
        void sortHerosToBe_shouldForgetTheHeroesOfTheCycleBefore_whenTheServerHasNotBeenStartedSince() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                olympiad.period = 1;
                addNoble(1, DUELIST, 50, 10, 5);
                olympiad.sortHerosToBe();
                olympiad.deleteNobles();
                addNoble(2, DUELIST, 50, 10, 5);
                olympiad.sortHerosToBe();
                return olympiad.heroesToBe.stream()
                        .map(hero -> hero.getInt(Olympiad.CHAR_ID))
                        .toList();
            });

            assertThat(actual).containsExactly(2);
        }
    }

    @Nested
    class ManualSelectHeroes {
        /** The points of the cycle are passes by then: others would become heroes. */
        @Test
        void manualSelectHeroes_shouldDoNothing_whenTheCycleHasEndedAlready() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                olympiad.period = 1;
                return olympiad.manualSelectHeroes();
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class GrantPasses {
        private final int bestRank = OlympiadConfig.OLYMPIAD_RANK1_POINTS;

        @AfterEach
        void restoreRank() {
            OlympiadConfig.OLYMPIAD_RANK1_POINTS = bestRank;
        }

        /** Thousands of nobles are a crowd: the points become passes at once, only the writes take turns. */
        @Test
        void grantPasses_shouldStoreWhatWasSettledAtOnce_whenItsTurnComesLater() {
            OlympiadConfig.OLYMPIAD_RANK1_POINTS = 100;
            final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
            doAnswer(call -> {
                        call.<Consumer<UUID>>getArgument(2).accept(new UUID(0, call.<Integer>getArgument(0)));
                        return null;
                    })
                    .when(persistence)
                    .applyToCharacter(anyInt(), any(), any());
            bind(PlayerPersistenceManager.class, PlayerPersistenceManager::getInstance, persistence);
            bind(Hero.class, Hero::getInstance, mock(Hero.class));

            try (BusyMassWork crowd = new BusyMassWork()) {
                final int left = WorldLoopExtension.callInPass(() -> {
                    addNoble(1, DUELIST, 50, 10, 5);
                    olympiad.period = 1;
                    olympiad.updateMonthlyData();
                    olympiad.rankNobles();
                    olympiad.grantPasses();
                    return olympiad.getNobleStats(1).getInt(Olympiad.POINTS);
                });
                assertThat(left).isZero();
                verifyNoInteractions(variables);

                crowd.end();

                verify(variables).upsert(new UUID(0, 1), Olympiad.UNCLAIMED_OLYMPIAD_PASSES_VAR, "110");
            }
        }
    }

    @Nested
    class GetLastNobleOlympiadPoints {
        @Test
        void getLastNobleOlympiadPoints_shouldAnswerThePointsOfTheLastPeriod_whenThePointsChangedSince() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                addNoble(1, DUELIST, 50, 10, 5);
                olympiad.updateMonthlyData();
                olympiad.getNobleStats(1).set(Olympiad.POINTS, 3);
                return olympiad.getLastNobleOlympiadPoints(1);
            });

            assertThat(actual).isEqualTo(50);
        }
    }

    @Nested
    class Load {
        @Test
        void load_shouldKeepTheNoblePoints_whenRestartedInTheValidationPeriod() {
            when(statuses.findAll())
                    .thenReturn(List.of(OlympiadStatus.builder()
                            .currentCycle(3)
                            .period(OlympiadPeriod.VALIDATION)
                            .validationEndsAt(WorldLoopExtension.WALL_START.plus(Duration.ofDays(1)))
                            .build()));
            when(nobles.findAll())
                    .thenReturn(List.of(OlympiadNoble.builder()
                            .characterId(new UUID(0, 1))
                            .classId(DUELIST)
                            .olympiadPoints(40)
                            .competitionsDone(10)
                            .competitionsWon(5)
                            .build()));
            when(snapshots.findAll())
                    .thenReturn(List.of(OlympiadNobleSnapshot.builder()
                            .characterId(new UUID(0, 1))
                            .classId(DUELIST)
                            .olympiadPoints(40)
                            .competitionsDone(10)
                            .competitionsWon(5)
                            .build()));
            OlympiadConfig.OLYMPIAD_MAX_POINTS = 10;

            final int actual = WorldLoopExtension.callInPass(() -> {
                olympiad.load();
                return olympiad.getNoblePoints(1);
            });

            assertThat(actual).isEqualTo(40);
        }
    }
}
