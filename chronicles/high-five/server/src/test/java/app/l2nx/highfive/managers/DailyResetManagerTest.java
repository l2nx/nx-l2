/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillSaves;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.Period;
import app.l2nx.highfive.period.PeriodKind;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.period.repository.ServerPeriodRepository;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterSkillSave;
import app.l2nx.highfive.repository.character.model.SkillRestoreType;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.vitality.model.Recommendation;
import app.l2nx.highfive.vitality.repository.CharacterRecommendationRepository;
import app.l2nx.highfive.vitality.repository.RecommendationTable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.stubbing.Answer;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionTemplate;

// The reset writes every offline character's rows, so tests reading those tables of their own characters wait.
@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("character_recommendations")
@ResourceLock("character_skill_saves")
class DailyResetManagerTest extends RepositoryTest {
    // The reset arms a periodic timer on the loop, so each test gets its own loop.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int WONDROUS_CUBIC = 2510;
    // From the extensions' wall start, 12:00 UTC, to the next 06:30.
    private static final Duration UNTIL_NEXT_RESET = Duration.ofHours(18).plusMinutes(30);

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe();
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, scheduler);
    private final IdManager ids = new IdManager(registry);
    private final CharacterRecommendationRepository recommendations =
            data.repository(CharacterRecommendationRepository.class);
    // Writes the stored rows; a test makes one write commit and then fail, as a commit whose answer was lost.
    private final CharacterRecommendationRepository answerLostOnce =
            mock(CharacterRecommendationRepository.class, delegatesTo(recommendations));
    private final ServerPeriods periods =
            new ServerPeriods(mock(ServerPeriodRepository.class), mock(JdbcAggregateOperations.class));
    private final CharacterBirthdayManager birthdays = mock(CharacterBirthdayManager.class);
    private final DailyResetManager manager = new DailyResetManager(
            data.repository(CharacterSkillSaveRepository.class),
            new Recommendations(new RecommendationTable(answerLostOnce), answerLostOnce),
            queries,
            new PlayerPersistenceManager(
                    mock(CharacterRepository.class),
                    mock(CharacterSkillSaveRepository.class),
                    mock(Reentries.class),
                    mock(ItemRepository.class),
                    mock(WorldMail.class),
                    ids,
                    mock(TransactionTemplate.class),
                    queries,
                    mock(CharInfoTable.class),
                    List.of()),
            periods,
            birthdays);

    private UUID characterId;

    private final SkillData skills = mock(SkillData.class);
    private MockedStatic<SkillData> skillData;

    @BeforeEach
    void bindSkills() {
        skillData = mockStatic(SkillData.class);
        skillData.when(SkillData::getInstance).thenReturn(skills);
    }

    @AfterEach
    void releaseSkills() {
        skillData.close();
    }

    @BeforeEach
    void storeCharacter() {
        characterId = insertCharacter();
        registry.handleOf(characterId);
        JDBC.sql("""
            INSERT INTO character_skill_saves (
                character_id, class_index, skill_id, skill_level, restore_type, reuse_delay_ms, reuse_ends_at,
                buff_order)
            VALUES (?, 0, ?, 1, 'REUSE', 86400000, ?, 1)\
            """)
                .param(characterId)
                .param(WONDROUS_CUBIC)
                .param(JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("""
            INSERT INTO character_recommendations (character_id, received, left_to_give, bonus_time_left_ms)
            VALUES (?, 25, 0, 0)\
            """).param(characterId).update();
    }

    private boolean reuseStored() {
        return JDBC.sql("SELECT count(*) FROM character_skill_saves WHERE character_id = ? AND skill_id = ?")
                        .param(characterId)
                        .param(WONDROUS_CUBIC)
                        .query(Integer.class)
                        .single()
                > 0;
    }

    private int received() {
        return received(characterId);
    }

    private static int received(UUID characterId) {
        return JDBC.sql("SELECT received FROM character_recommendations WHERE character_id = ?")
                .param(characterId)
                .query(Integer.class)
                .single();
    }

    private static UUID storeRecommendations(int received) {
        final UUID characterId = insertCharacter();
        JDBC.sql("""
            INSERT INTO character_recommendations (character_id, received, left_to_give, bonus_time_left_ms)
            VALUES (?, ?, 0, 0)\
            """).param(characterId).param(received).update();
        return characterId;
    }

    private Answer<Void> commitAndLoseTheAnswer() {
        return invocation -> {
            delegatesTo(recommendations).answer(invocation);
            throw new QueryTimeoutException("connection lost after the commit");
        };
    }

    private Runnable scheduledRetry() {
        final ArgumentCaptor<Runnable> retry = ArgumentCaptor.captor();
        verify(scheduler).schedule(retry.capture(), any(Instant.class));
        return retry.getValue();
    }

    private boolean resetInFlight() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.inFlightAggregates().isInFlight(OfflineRows.OF_EVERYBODY));
    }

    private void loadAfterTodaysReset() {
        WorldLoopExtension.runInPass(() -> {
            periods.set(PeriodKind.DAILY_RESET, new Period(ClockBridge.wallMillis(), 0));
            manager.load();
        });
    }

    private static LocalDate today() {
        return WorldLoopExtension.callInPass(() -> LocalDate.now(ClockBridge.wallClock()));
    }

    private Recommendation hold(Player player) {
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        final Recommendation recommendation = new Recommendation();
        recommendation.setReceived(25);
        WorldLoopExtension.runInPass(() -> {
            Recommendation.KEY.attach(player, recommendation);
            WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(characterId)
                            .player(player)
                            .parts(List.of())
                            .build());
        });
        return recommendation;
    }

    // The test's wall clock stands still, so the reset would record the value the load found: a marker tells them
    // apart.
    private long forgetTheRecordedReset() {
        WorldLoopExtension.runInPass(() -> periods.set(PeriodKind.DAILY_RESET, Period.NONE));
        return 0;
    }

    private long recordedReset() {
        return WorldLoopExtension.callInPass(
                () -> periods.of(PeriodKind.DAILY_RESET).beginsAt());
    }

    private static void passToTheNextReset() {
        WorldLoopExtension.passAfter(UNTIL_NEXT_RESET);
    }

    @Nested
    class AtStartup {
        @Test
        void load_shouldResetTheRowsOfOfflineCharactersInTheStartupPass_whenTheResetIsDue() {
            WorldLoopExtension.runInPass(manager::load);

            assertThat(reuseStored()).as("reuse once the startup pass ended").isFalse();
            assertThat(received()).as("received once the startup pass ended").isEqualTo(5);
            assertThat(executor).isEmpty();
            assertThat(resetInFlight()).isFalse();
        }

        @Test
        void load_shouldResetNothing_whenTheResetOfTheDayRanExactlyAtItsHour() {
            WorldLoopExtension.runInPass(() -> {
                final ZonedDateTime hour =
                        ZonedDateTime.now(ClockBridge.wallClock()).with(LocalTime.of(6, 30));
                periods.set(PeriodKind.DAILY_RESET, new Period(hour.toInstant().toEpochMilli(), 0));
                manager.load();
            });

            assertThat(reuseStored()).isTrue();
            assertThat(received()).isEqualTo(25);
        }

        @Test
        void load_shouldLeaveReceivedOfAnOfflineCharacter_whenItsRowWasResetThatDayBeforeTheRestart() {
            JDBC.sql("UPDATE character_recommendations SET daily_reset_on = ? WHERE character_id = ?")
                    .param(today())
                    .param(characterId)
                    .update();

            WorldLoopExtension.runInPass(manager::load);

            assertThat(received()).isEqualTo(25);
        }

        @Test
        void load_shouldLeaveAHeldCharacter_whenItsMemoryWasResetThatDayBeforeTheRestart() {
            final Player player = mock(Player.class);
            final Recommendation recommendation = hold(player);
            recommendation.setResetOn(today());

            WorldLoopExtension.runInPass(manager::load);

            assertThat(recommendation.getReceived()).isEqualTo(25);
        }
    }

    @Nested
    class Scheduled {
        @Test
        void load_shouldResetTheRowsOfOfflineCharactersOffTheLoop_atTheNextReset() {
            loadAfterTodaysReset();

            passToTheNextReset();
            assertThat(reuseStored()).as("reuse before the background write").isTrue();
            assertThat(received()).as("received before the background write").isEqualTo(25);
            WorldLoopExtension.settle(executor);

            assertThat(reuseStored()).isFalse();
            assertThat(received()).isEqualTo(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void load_shouldSendTheBirthdayGifts_atTheNextReset() {
            loadAfterTodaysReset();
            verify(birthdays, never()).sendGifts(any());

            passToTheNextReset();

            verify(birthdays).sendGifts(any());
        }

        @Test
        void load_shouldHoldTheResetMark_untilTheBulkWritesEnded() {
            loadAfterTodaysReset();

            passToTheNextReset();
            assertThat(resetInFlight()).as("mark while the bulk writes run").isTrue();
            WorldLoopExtension.settle(executor);

            assertThat(resetInFlight()).isFalse();
        }

        @Test
        void load_shouldResetALoadingCharacterOffTheLoop_onceItsLoadEndedOutsideTheWorld() {
            loadAfterTodaysReset();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(characterId));

            passToTheNextReset();
            WorldLoopExtension.settle(executor);
            assertThat(reuseStored())
                    .as("reuse of the loading character after the bulk write")
                    .isTrue();
            assertThat(received())
                    .as("received of the loading character after the bulk write")
                    .isEqualTo(25);
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(characterId));
            WorldLoopExtension.settle(executor);

            assertThat(reuseStored()).isFalse();
            assertThat(received()).isEqualTo(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void load_shouldResetACharacterMemoryHoldsInMemoryOnly_andMarkItsMemoryWithTheDay_atTheNextReset() {
            final Player player = mock(Player.class);
            final Recommendation recommendation = hold(player);
            loadAfterTodaysReset();

            passToTheNextReset();
            WorldLoopExtension.settle(executor);
            assertThat(recommendation.getResetOn()).isEqualTo(today());
            assertThat(reuseStored()).as("reuse row of the held character").isTrue();
            assertThat(received()).as("received row of the held character").isEqualTo(25);
            assertThat(recommendation.getLeftToGive()).isEqualTo(20);
            assertThat(recommendation.getReceived()).isEqualTo(5);
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        /** Thousands online are a crowd; a character on its way out has no later turn. */
        @ParameterizedTest(name = "online: {0}")
        @ValueSource(booleans = {true, false})
        void load_shouldLetAPlayerWaitForItsTurn_onlyWhileItIsOnline(boolean online) {
            final long[] nanos = new long[1];
            final MassWork previous = MassWork.swap(
                    new MassWork(() -> nanos[0] += Duration.ofSeconds(1).toNanos()));
            try {
                final Player player = mock(Player.class);
                when(player.isOnline()).thenReturn(online);
                final Recommendation recommendation = hold(player);
                loadAfterTodaysReset();
                WorldLoopExtension.runInPass(() -> WorldPartition.loop()
                        .schedule(
                                () -> MassWork.run(MassWork.Kind.CROWD, () -> {}),
                                UNTIL_NEXT_RESET.minusMinutes(1).toMillis(),
                                TimeUnit.MILLISECONDS));

                passToTheNextReset();
                assertThat(recommendation.getResetOn()).isEqualTo(online ? null : today());

                WorldLoopExtension.passAfter(Duration.ofMillis(25));
                assertThat(recommendation.getResetOn()).isEqualTo(today());
            } finally {
                MassWork.swap(previous);
            }
        }

        @Test
        void load_shouldDropTheDailySkillSavesEveryClassOfAHeldCharacterKeeps_atTheNextReset() {
            final Player player = mock(Player.class);
            when(player.getEffectList()).thenReturn(mock(EffectList.class));
            final CharacterSkillSave cubic = CharacterSkillSave.builder()
                    .id(new CharacterSkillSave.Key(UUID.randomUUID(), 1, WONDROUS_CUBIC, 1))
                    .restoreType(SkillRestoreType.REUSE)
                    .build();
            WorldLoopExtension.runInPass(() -> SkillSaves.load(player, Map.of(1, List.of(cubic)), null));
            hold(player);
            loadAfterTodaysReset();

            passToTheNextReset();
            WorldLoopExtension.settle(executor);

            final List<CharacterSkillSave> actual = WorldLoopExtension.callInPass(() -> SkillSaves.rows(player, 0));
            assertThat(actual).isEmpty();
        }

        @Test
        void load_shouldEnableTheDailySkillOfAHeldCharacter_andSendItsCoolTimes_atTheNextReset() {
            final Skill cubic = mock(Skill.class);
            when(skills.getSkill(WONDROUS_CUBIC, 1)).thenReturn(cubic);
            final Player player = mock(Player.class);
            WorldLoopExtension.runInPass(() -> Cooldowns.start(player, cubic, UNTIL_NEXT_RESET.toMillis() * 2));
            hold(player);

            loadAfterTodaysReset();
            passToTheNextReset();
            WorldLoopExtension.settle(executor);

            verify(player).tell(new CooldownsShown(List.of()));
        }

        @Test
        void load_shouldWriteTheBulkResetAgain_andLowerReceivedOnce_whenTheAnswerOfItsCommitIsLost() {
            when(scheduler.getClock()).thenReturn(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
            doAnswer(commitAndLoseTheAnswer())
                    .doAnswer(delegatesTo(recommendations))
                    .when(answerLostOnce)
                    .resetDaily(any(LocalDate.class), anyInt(), anyLong(), anyInt(), anyCollection());
            loadAfterTodaysReset();
            final long notRecorded = forgetTheRecordedReset();

            passToTheNextReset();
            WorldLoopExtension.settle(executor);
            final boolean heldAfterTheLostAnswer = resetInFlight();
            final long recordedAfterTheLostAnswer = recordedReset();
            scheduledRetry().run();
            WorldLoopExtension.settle(executor);

            assertThat(heldAfterTheLostAnswer)
                    .as("mark while the reset is not confirmed")
                    .isTrue();
            assertThat(recordedAfterTheLostAnswer)
                    .as("the day is recorded only once the offline rows committed")
                    .isEqualTo(notRecorded);
            assertThat(recordedReset()).isEqualTo(WorldLoopExtension.callInPass(ClockBridge::wallMillis));
            assertThat(reuseStored()).isFalse();
            assertThat(received()).isEqualTo(5);
            assertThat(resetInFlight()).isFalse();
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void load_shouldWriteTheResetOfABusyCharacterWithoutAHandleAgain_andLowerReceivedOnce_whenItsAnswerIsLost() {
            final UUID busy = storeRecommendations(45);
            when(scheduler.getClock()).thenReturn(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
            doAnswer(commitAndLoseTheAnswer())
                    .doAnswer(delegatesTo(recommendations))
                    .when(answerLostOnce)
                    .resetDaily(eq(busy), any(LocalDate.class), anyInt(), anyLong(), anyInt());
            loadAfterTodaysReset();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(busy));

            passToTheNextReset();
            WorldLoopExtension.settle(executor);
            final boolean heldAfterTheLostAnswer = WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(busy));
            scheduledRetry().run();
            WorldLoopExtension.settle(executor);

            assertThat(heldAfterTheLostAnswer)
                    .as("character held while its reset is not confirmed")
                    .isTrue();
            assertThat(received(busy)).isEqualTo(25);
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.inFlightAggregates().isInFlight(busy)))
                    .isFalse();
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void load_shouldEndTheResetMarkAndLeaveTheDayUnrecorded_whenTheBulkResetIsRefused() {
            doAnswer(invocation -> {
                        throw new IllegalStateException("bug");
                    })
                    .when(answerLostOnce)
                    .resetDaily(any(LocalDate.class), anyInt(), anyLong(), anyInt(), anyCollection());
            loadAfterTodaysReset();
            final long notRecorded = forgetTheRecordedReset();

            passToTheNextReset();
            WorldLoopExtension.settle(executor);

            assertThat(resetInFlight()).isFalse();
            assertThat(recordedReset()).as("the next start runs the day again").isEqualTo(notRecorded);
        }

        @Test
        void load_shouldEndTheMarkOfABusyCharacterWithoutAHandle_whenItsResetIsRefused() {
            final UUID busy = storeRecommendations(45);
            doAnswer(invocation -> {
                        throw new IllegalStateException("bug");
                    })
                    .when(answerLostOnce)
                    .resetDaily(eq(busy), any(LocalDate.class), anyInt(), anyLong(), anyInt());
            loadAfterTodaysReset();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(busy));

            passToTheNextReset();
            WorldLoopExtension.settle(executor);

            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.inFlightAggregates().isInFlight(busy)))
                    .isFalse();
        }
    }
}
