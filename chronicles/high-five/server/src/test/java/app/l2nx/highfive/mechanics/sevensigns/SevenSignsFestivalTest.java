/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.TransactionRecorder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.sevensigns.SevenSignsFestivalScoreRepository;
import app.l2nx.highfive.repository.sevensigns.model.Cabal;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsFestivalScore;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.util.Streamable;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SEVEN_SIGNS")
@ResourceLock("SevenSignsFestival")
class SevenSignsFestivalTest {
    private static final long MANAGER_START = 120_000;
    private static final long CYCLE = 2_280_000;
    private static final long SIGNUP = 1_140_000;
    private static final long LENGTH = 1_080_000;
    private static final long FIRST_SPAWN = 120_000;
    private static final long SECOND_SPAWN = 540_000;
    private static final long CHEST_SPAWN = 900_000;
    private static final long STEP = 1000;
    private static final int RESTORED_CYCLE = 7;
    private static final int OFFERING = 5901;
    private static final int PARTICIPANT = 0x10000001;
    private static final UUID PARTICIPANT_ID = UUID.randomUUID();
    private static final UUID SEVEN_SIGNS_ID = AggregateIds.named(SevenSignsAggregate.TYPE);
    private static final UUID FESTIVAL_ID = AggregateIds.named(SevenSignsFestivalAggregate.TYPE);

    private final SevenSignsFestivalScoreRepository scores = mock(SevenSignsFestivalScoreRepository.class);
    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final DataAccessStrategy updates = mock(DataAccessStrategy.class);
    private final SevenSigns signs = mock(SevenSigns.class);
    private final HeldItems items = new HeldItems();
    private MockedStatic<SevenSigns> sevenSigns;
    private MockedStatic<SpawnTable> spawnTables;
    private MockedConstruction<Spawn> spawns;
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private SevenSignsFestival festival;
    private long now;

    @BeforeEach
    void startFestival() {
        items.template(Inventory.ANCIENT_ADENA_ID, "is_stackable", true);
        when(signs.isCompetitionPeriod()).thenReturn(true);
        when(signs.getMilliToPeriodChange()).thenReturn(Long.MAX_VALUE);
        sevenSigns = mockStatic(SevenSigns.class);
        sevenSigns.when(SevenSigns::getInstance).thenReturn(signs);
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        final FestivalMonster monster = mock(FestivalMonster.class, RETURNS_DEEP_STUBS);
        spawns = mockConstruction(
                Spawn.class, (spawn, context) -> when(spawn.doSpawn()).thenReturn(monster));
        // A linked save writes through it, so nothing stays linked for the next test.
        when(template.insertAll(any()))
                .thenAnswer(
                        call -> Streamable.of(call.<Iterable<?>>getArgument(0)).toList());
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
        festival = new SevenSignsFestival(scores, template);
    }

    @AfterEach
    void restore() {
        bridges.forEach(MockedStatic::close);
        items.close();
        if (festival.managerScheduledTask != null) {
            WorldLoopExtension.runInPass(() -> festival.managerScheduledTask.cancel(false));
        }
        // The loop outlives the test: a running festival finishes while its mocks still answer.
        for (int i = 0; i < 16; i++) {
            WorldLoopExtension.passAfter(Duration.ofMillis(CYCLE));
        }
        spawns.close();
        spawnTables.close();
        sevenSigns.close();
    }

    @Nested
    class ResetFestivalData {
        @Test
        void resetFestivalData_shouldTakeTheOfferings_evenFromWhoLeavesBeforeItsTurn() {
            final EtcItem offering = items.template(OFFERING, "is_stackable", true);
            final Player leaving = WorldLoopExtension.callInPass(() -> {
                final Player player = items.player(80, 80, 1_000_000);
                when(player.isPlayer()).thenReturn(true);
                items.hold(player.getInventory(), offering, 40);
                World.addObject(player);
                return player;
            });

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    festival.accumulatedBonuses.addAll(Collections.nCopies(SevenSignsFestival.FESTIVAL_COUNT, 0));
                    festival.resetFestivalData();
                    MassWork.finish(leaving);
                });

                assertThat(WorldLoopExtension.callInPass(
                                () -> leaving.getInventory().getInventoryItemCount(OFFERING, -1)))
                        .isZero();
                others.end();
            } finally {
                WorldLoopExtension.runInPass(() -> World.removeObject(leaving));
            }
        }
    }

    @Nested
    class GetHighestScore {
        @Test
        void getHighestScore_shouldReadTheRestoredCycle_whenTheCycleLoadedAfterConstruction() {
            when(signs.getCurrentCycle()).thenReturn(RESTORED_CYCLE);
            when(scores.findAll())
                    .thenReturn(List.of(SevenSignsFestivalScore.builder()
                            .id(new SevenSignsFestivalScore.Key(RESTORED_CYCLE, 0, Cabal.DUSK))
                            .scoredAt(Instant.EPOCH)
                            .score(42)
                            .memberIds(List.of())
                            .paidMemberIds(List.of())
                            .build()));

            final int score = WorldLoopExtension.callInPass(() -> {
                festival.restoreFestivalData(SevenSignsStatus.builder().build());
                return festival.getHighestScore(SevenSigns.CABAL_DUSK, 0);
            });

            assertThat(score).isEqualTo(42);
        }
    }

    @Nested
    class ValueChange {
        /** The change a move pays for, and the aggregate that holds its state. */
        record Change(Consumer<SevenSignsFestival> change, UUID holder) {}

        @BeforeEach
        void bindNames() {
            knowCharacters(Map.of(PARTICIPANT, PARTICIPANT_ID));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void valueChange_shouldLinkItsAggregateToTheMove_whenMadeInsideOne(Change change) {
            when(signs.getCurrentCycle()).thenReturn(RESTORED_CYCLE);
            when(signs.getPlayerCabal(PARTICIPANT)).thenReturn(SevenSigns.CABAL_DUSK);
            when(signs.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DUSK);
            when(scores.findAll()).thenReturn(List.of(score(Cabal.DUSK), score(Cabal.DAWN)));

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().register(new SevenSignsAggregate(SEVEN_SIGNS_ID, List.of()));
                festival.restoreFestivalData(
                        SevenSignsStatus.builder().accumulatedBonus0(40).build());
                festival.duskPreviousParticipants.put(0, List.of(PARTICIPANT));
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    change.change().accept(festival);
                });
                return WorldPartition.writeBehind().isLinked(change.holder());
            });

            assertThat(actual).isTrue();
        }

        static Stream<Named<Change>> changes() {
            return Stream.of(
                    Named.of(
                            "stones offered into the bonus",
                            new Change(
                                    festival -> festival.addAccumulatedBonus(0, SevenSigns.SEAL_STONE_RED_ID, 3),
                                    SEVEN_SIGNS_ID)),
                    Named.of(
                            "bonus paid to a winner",
                            new Change(
                                    festival -> festival.distribAccumulatedBonus(leader(), mock(Npc.class)),
                                    SEVEN_SIGNS_ID)),
                    Named.of(
                            "offerings registered as a score",
                            new Change(
                                    festival -> festival.setFinalScore(leader(), SevenSigns.CABAL_DUSK, 0, 500),
                                    FESTIVAL_ID)));
        }

        private static SevenSignsFestivalScore score(Cabal cabal) {
            return SevenSignsFestivalScore.builder()
                    .id(new SevenSignsFestivalScore.Key(RESTORED_CYCLE, 0, cabal))
                    .score(0)
                    .memberIds(cabal == Cabal.DUSK ? List.of(PARTICIPANT_ID) : List.of())
                    .paidMemberIds(List.of())
                    .build();
        }

        private static Player leader() {
            final Player leader = mock(Player.class);
            when(leader.getObjectId()).thenReturn(PARTICIPANT);
            when(leader.getCharacterId()).thenReturn(PARTICIPANT_ID);
            when(leader.getInventory()).thenReturn(mock(PlayerInventory.class));
            return leader;
        }
    }

    @Nested
    class SetFinalScore {
        private static final int OTHER_PARTICIPANT = 0x10000002;
        private static final UUID OTHER_PARTICIPANT_ID = UUID.randomUUID();
        private static final int POINTS = SevenSignsFestival.FESTIVAL_LEVEL_SCORES[0];

        /** A score an earlier party registered for the cabal of the test or for the other one. */
        record Registered(boolean own, long score) {}

        @BeforeEach
        void beginTheCycle() {
            knowCharacters(Map.of(PARTICIPANT, PARTICIPANT_ID, OTHER_PARTICIPANT, OTHER_PARTICIPANT_ID));
            when(signs.getCurrentCycle()).thenReturn(RESTORED_CYCLE);
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.writeBehind().register(new SevenSignsAggregate(SEVEN_SIGNS_ID, List.of())));
            restore(List.of(noScore(Cabal.DAWN), noScore(Cabal.DUSK)));
        }

        @ParameterizedTest
        @MethodSource("scores")
        void setFinalScore_shouldKeepTheBestScore_andGiveThePointsToWhoGoesPastTheOtherCabal(
                int cabal, List<Registered> before, long score, boolean kept, int timesPointsGiven) {
            before.forEach(earlier -> {
                register(earlier.own() ? cabal : other(cabal), earlier.score(), PARTICIPANT);
                WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            });
            clearInvocations(signs);

            final boolean actual = register(cabal, score, OTHER_PARTICIPANT);

            assertThat(actual).as("the highest score of the cabal").isEqualTo(kept);
            final SevenSignsFestivalScore row = rowOf(cabal);
            assertThat(row.score()).isEqualTo((int) score);
            assertThat(row.memberIds()).containsExactly(kept ? OTHER_PARTICIPANT_ID : PARTICIPANT_ID);
            verify(signs, times(timesPointsGiven)).addFestivalScore(cabal, POINTS);
        }

        static Stream<Arguments> scores() {
            final Registered own50 = new Registered(true, 50);
            final Registered own100 = new Registered(true, 100);
            final Registered other50 = new Registered(false, 50);
            final Registered other100 = new Registered(false, 100);
            return Stream.of(SevenSigns.CABAL_DAWN, SevenSigns.CABAL_DUSK)
                    .flatMap(cabal -> Stream.of(
                            argumentSet("ahead, " + cabal, cabal, List.of(own100, other50), 120, true, 0),
                            argumentSet("first at a tie, " + cabal, cabal, List.of(own100, other100), 120, true, 0),
                            argumentSet("second at a tie, " + cabal, cabal, List.of(other100, own100), 120, true, 1),
                            argumentSet("goes past, " + cabal, cabal, List.of(own50, other100), 120, true, 1),
                            argumentSet("still behind, " + cabal, cabal, List.of(own50, other100), 70, true, 0),
                            argumentSet("the first score, " + cabal, cabal, List.of(), 5, true, 1),
                            argumentSet("not above its own, " + cabal, cabal, List.of(own100), 100, false, 0)));
        }

        @ParameterizedTest
        @ValueSource(ints = {SevenSigns.CABAL_DAWN, SevenSigns.CABAL_DUSK})
        void setFinalScore_shouldKnowWhoWasFirstAtATie_afterARestart(int cabal) {
            register(cabal, 100, PARTICIPANT);
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            register(other(cabal), 100, PARTICIPANT);
            restore(WorldLoopExtension.callInPass(festival::scoreRows));
            clearInvocations(signs);

            final boolean actual = register(cabal, 120, OTHER_PARTICIPANT);

            assertThat(actual).isTrue();
            verify(signs, never()).addFestivalScore(anyInt(), anyInt());
        }

        @ParameterizedTest
        @ValueSource(ints = {SevenSigns.CABAL_DAWN, SevenSigns.CABAL_DUSK})
        void setFinalScore_shouldKnowWhoWasFirstAtATie_whenBothScoresAreOfOnePass(int cabal) {
            WorldLoopExtension.runInPass(() -> {
                registerNow(cabal, 100, PARTICIPANT);
                registerNow(other(cabal), 100, PARTICIPANT);
            });
            clearInvocations(signs);

            final boolean actual = register(cabal, 120, OTHER_PARTICIPANT);

            assertThat(actual).isTrue();
            verify(signs, never()).addFestivalScore(anyInt(), anyInt());
        }

        private boolean register(int cabal, long score, int participant) {
            return WorldLoopExtension.callInPass(() -> registerNow(cabal, score, participant));
        }

        private boolean registerNow(int cabal, long score, int participant) {
            (cabal == SevenSigns.CABAL_DAWN ? festival.dawnPreviousParticipants : festival.duskPreviousParticipants)
                    .put(0, List.of(participant));
            return festival.setFinalScore(mock(Player.class), cabal, 0, score);
        }

        private SevenSignsFestivalScore rowOf(int cabal) {
            final Cabal expected = cabal == SevenSigns.CABAL_DAWN ? Cabal.DAWN : Cabal.DUSK;
            return WorldLoopExtension.callInPass(festival::scoreRows).stream()
                    .filter(row -> row.id().cabal() == expected)
                    .findFirst()
                    .orElseThrow();
        }

        private void restore(List<SevenSignsFestivalScore> stored) {
            when(scores.findAll()).thenReturn(stored);
            WorldLoopExtension.runInPass(() ->
                    festival.restoreFestivalData(SevenSignsStatus.builder().build()));
        }

        private static int other(int cabal) {
            return cabal == SevenSigns.CABAL_DAWN ? SevenSigns.CABAL_DUSK : SevenSigns.CABAL_DAWN;
        }

        private static SevenSignsFestivalScore noScore(Cabal cabal) {
            return SevenSignsFestivalScore.builder()
                    .id(new SevenSignsFestivalScore.Key(RESTORED_CYCLE, 0, cabal))
                    .score(0)
                    .memberIds(List.of())
                    .paidMemberIds(List.of())
                    .build();
        }
    }

    @Nested
    class DistribAccumulatedBonus {
        private static final UUID SECOND_ID = UUID.randomUUID();
        private static final UUID THIRD_ID = UUID.randomUUID();
        private static final UUID LOSER_ID = UUID.randomUUID();

        private final Map<UUID, Long> ancientAdena = new HashMap<>();
        private MockedStatic<IdManager> idBridge;

        @BeforeEach
        void duskWonTheCompetition() {
            idBridge = mockStatic(IdManager.class);
            idBridge.when(IdManager::getInstance).thenReturn(mock(IdManager.class));
            when(signs.getCurrentCycle()).thenReturn(RESTORED_CYCLE);
            when(signs.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DUSK);
            when(signs.getPlayerCabal(PARTICIPANT)).thenReturn(SevenSigns.CABAL_DUSK);
        }

        @AfterEach
        void releaseIds() {
            idBridge.close();
        }

        @ParameterizedTest
        @MethodSource("claimants")
        void distribAccumulatedBonus_shouldPayOnlyAMemberOfTheWinningParty(UUID characterId, long expected) {
            restore(40, 0, party(0, Cabal.DUSK, PARTICIPANT_ID), party(0, Cabal.DAWN, LOSER_ID));

            claim(characterId);

            assertThat(ancientAdena.getOrDefault(characterId, 0L)).isEqualTo(expected);
        }

        static Stream<Arguments> claimants() {
            return Stream.of(
                    Arguments.argumentSet("the member", PARTICIPANT_ID, 40),
                    Arguments.argumentSet("another character on the handle of a deleted member", UUID.randomUUID(), 0),
                    Arguments.argumentSet("a member of the losing party", LOSER_ID, 0));
        }

        @Test
        void distribAccumulatedBonus_shouldPayNothing_whenTheCompetitionEndedInATie() {
            when(signs.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_NULL);
            when(signs.getPlayerCabal(PARTICIPANT)).thenReturn(SevenSigns.CABAL_NULL);
            restore(40, 0, party(0, Cabal.DUSK, PARTICIPANT_ID));

            assertThat(claim(PARTICIPANT_ID)).isZero();
        }

        @ParameterizedTest
        @MethodSource("pools")
        void distribAccumulatedBonus_shouldPayTheWholePool_withTheRemainderToTheLastClaimer(
                int pool, List<Integer> expected) {
            restore(pool, 0, party(0, Cabal.DUSK, PARTICIPANT_ID, SECOND_ID, THIRD_ID));

            final List<Integer> actual = List.of(claim(PARTICIPANT_ID), claim(SECOND_ID), claim(THIRD_ID));

            assertThat(actual).isEqualTo(expected);
            assertThat(WorldLoopExtension.callInPass(() -> festival.getAccumulatedBonus(0)))
                    .as("rest of the pool")
                    .isZero();
        }

        static Stream<Arguments> pools() {
            return Stream.of(
                    Arguments.argumentSet("divides evenly", 9, List.of(3, 3, 3)),
                    Arguments.argumentSet("leaves a remainder", 11, List.of(3, 4, 4)),
                    Arguments.argumentSet("smaller than the party", 2, List.of(0, 1, 1)));
        }

        @Test
        void distribAccumulatedBonus_shouldPayNothing_whenTheMemberClaimedBeforeARestart() {
            restore(40, 0, party(0, Cabal.DUSK, PARTICIPANT_ID, SECOND_ID));
            claim(PARTICIPANT_ID);
            final List<SevenSignsFestivalScore> stored = WorldLoopExtension.callInPass(festival::scoreRows);

            restore(20, 0, stored.toArray(SevenSignsFestivalScore[]::new));

            assertThat(claim(PARTICIPANT_ID)).isZero();
            assertThat(claim(SECOND_ID)).isEqualTo(20);
        }

        @Test
        void distribAccumulatedBonus_shouldPayEachPartyOnce_whenTheMemberIsInSeveralWinningParties() {
            restore(40, 30, party(0, Cabal.DUSK, PARTICIPANT_ID), party(1, Cabal.DUSK, PARTICIPANT_ID, SECOND_ID));

            claim(PARTICIPANT_ID);
            claim(PARTICIPANT_ID);

            assertThat(ancientAdena).isEqualTo(Map.of(PARTICIPANT_ID, 55L));
        }

        @Test
        void distribAccumulatedBonus_shouldRecordNoClaim_whenThePoolIsEmpty() {
            restore(0, 0, party(0, Cabal.DUSK, PARTICIPANT_ID));

            claim(PARTICIPANT_ID);

            assertThat(WorldLoopExtension.callInPass(festival::scoreRows))
                    .extracting(SevenSignsFestivalScore::paidMemberIds)
                    .containsExactly(List.of());
        }

        @Test
        void distribAccumulatedBonus_shouldCommitTheClaimThePoolAndTheAncientAdena_inOneTransaction() {
            final TransactionRecorder recorder = recordTransactions();

            claim(PARTICIPANT_ID);

            assertThat(recorder.events())
                    .containsExactly("begin", "paid [" + PARTICIPANT_ID + "]", "pool 20", "ancient adena 20", "commit");
        }

        @Test
        void distribAccumulatedBonus_shouldCommitTheClaimThePoolAndTheAncientAdenaAgain_whenTheCommitFailed() {
            final TransactionRecorder recorder = recordTransactions();
            recorder.failTheNextCommit();

            claim(PARTICIPANT_ID);
            WorldLoopExtension.passAfter(Duration.ZERO);
            assertThat(unsaved(FESTIVAL_ID, SEVEN_SIGNS_ID, PARTICIPANT_ID))
                    .as("unsaved after the failure")
                    .containsOnly(true);
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(recorder.events())
                    .containsExactly(
                            "begin",
                            "paid [" + PARTICIPANT_ID + "]",
                            "pool 20",
                            "ancient adena 20",
                            "begin",
                            "paid [" + PARTICIPANT_ID + "]",
                            "pool 20",
                            "ancient adena 20",
                            "commit");
            assertThat(unsaved(FESTIVAL_ID, SEVEN_SIGNS_ID, PARTICIPANT_ID))
                    .as("unsaved after the retry")
                    .containsOnly(false);
        }

        private TransactionRecorder recordTransactions() {
            final TransactionRecorder recorder = TransactionRecorder.install();
            doAnswer(call -> {
                        final SevenSignsFestivalScore row = call.getArgument(0);
                        recorder.record("paid " + row.paidMemberIds());
                        return true;
                    })
                    .when(updates)
                    .update(any(), any());
            restore(40, 0, party(0, Cabal.DUSK, PARTICIPANT_ID, SECOND_ID));
            recorder.register(SEVEN_SIGNS_ID, "pool", () -> (long) festival.getAccumulatedBonus(0));
            recorder.register(PARTICIPANT_ID, "ancient adena", () -> ancientAdena.getOrDefault(PARTICIPANT_ID, 0L));
            return recorder;
        }

        private static List<Boolean> unsaved(UUID... ids) {
            return WorldLoopExtension.callInPass(() -> Stream.of(ids)
                    .map(WorldPartition.writeBehind()::hasUnsavedChanges)
                    .toList());
        }

        private void restore(int pool, int secondPool, SevenSignsFestivalScore... stored) {
            when(scores.findAll()).thenReturn(List.of(stored));
            WorldLoopExtension.runInPass(() -> festival.restoreFestivalData(SevenSignsStatus.builder()
                    .accumulatedBonus0(pool)
                    .accumulatedBonus1(secondPool)
                    .build()));
        }

        private static SevenSignsFestivalScore party(int festivalId, Cabal cabal, UUID... memberIds) {
            return SevenSignsFestivalScore.builder()
                    .id(new SevenSignsFestivalScore.Key(RESTORED_CYCLE, festivalId, cabal))
                    .score(10)
                    .memberIds(List.of(memberIds))
                    .paidMemberIds(List.of())
                    .build();
        }

        // Every claimant is on the same handle: the party is known by character ids only.
        private int claim(UUID characterId) {
            final Player claimant = mock(Player.class);
            when(claimant.getObjectId()).thenReturn(PARTICIPANT);
            when(claimant.getCharacterId()).thenReturn(characterId);
            when(claimant.getPort()).thenReturn(ClientPort.DETACHED);
            final PlayerInventory bag = mock(PlayerInventory.class);
            when(claimant.getInventory()).thenReturn(bag);
            when(bag.addItem(any(), eq(Inventory.ANCIENT_ADENA_ID), anyLong(), any(), any()))
                    .thenAnswer(call -> {
                        // The inventory joins the running move with its holder.
                        WorldPartition.writeBehind().join(characterId);
                        ancientAdena.merge(characterId, call.getArgument(2), Long::sum);
                        return null;
                    });
            return WorldLoopExtension.callInPass(() -> festival.distribAccumulatedBonus(claimant, mock(Npc.class)));
        }
    }

    @Nested
    class GetParticipants {
        @Test
        void getParticipants_shouldRejectChanges_whenTheCallerEditsTheList() {
            final List<Integer> participants = WorldLoopExtension.callInPass(() -> {
                festival.duskFestivalParticipants.put(0, new ArrayList<>(List.of(PARTICIPANT)));
                return festival.getParticipants(SevenSigns.CABAL_DUSK, 0);
            });

            assertThatThrownBy(() -> participants.add(PARTICIPANT)).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class IsFestivalArcher {
        @ParameterizedTest
        @MethodSource("firstWaves")
        void isFestivalArcher_shouldNameTheLastFourOfTheFirstWave(int[][] wave) {
            assertThat(List.of(wave))
                    .filteredOn(spawn -> SevenSignsFestival.isFestivalArcher(spawn[4]))
                    .containsExactly(Arrays.copyOfRange(wave, wave.length - 4, wave.length));
        }

        static Stream<Arguments> firstWaves() {
            return IntStream.range(0, SevenSignsFestival.FESTIVAL_COUNT)
                    .boxed()
                    .flatMap(room -> Stream.of(
                            argumentSet("Dawn " + room, (Object) SevenSignsFestival.FESTIVAL_DAWN_PRIMARY_SPAWNS[room]),
                            argumentSet(
                                    "Dusk " + room, (Object) SevenSignsFestival.FESTIVAL_DUSK_PRIMARY_SPAWNS[room])));
        }
    }

    @Nested
    class SecondWave {
        @ParameterizedTest
        @CsvSource({"0, 18011, 18016", "1, 18021, 18026", "2, 18031, 18036", "3, 18041, 18046", "4, 18051, 18056"})
        void secondWave_shouldBringSixArchersAndFourMarksmenOfTheRoom_forBothCabals(
                int room, int archer, int marksman) {
            final Map<Integer, Long> expected = Map.of(archer, 6L, marksman, 4L);

            assertThat(monstersOf(SevenSignsFestival.FESTIVAL_DAWN_SECONDARY_SPAWNS[room]))
                    .as("Dawn")
                    .isEqualTo(expected);
            assertThat(monstersOf(SevenSignsFestival.FESTIVAL_DUSK_SECONDARY_SPAWNS[room]))
                    .as("Dusk")
                    .isEqualTo(expected);
        }

        private static Map<Integer, Long> monstersOf(int[][] wave) {
            return Stream.of(wave).collect(Collectors.groupingBy(spawn -> spawn[4], Collectors.counting()));
        }
    }

    @Nested
    class SignedUpParty {
        private static final String TOWN = "town";
        private static final int DAWN = SevenSigns.CABAL_DAWN;

        /** Where a player was sent: the x of the place it came from, or the town. */
        record Move(Player player, Object to) {}

        private final List<Move> moves = new ArrayList<>();
        private final List<Player> known = new ArrayList<>();
        private final List<Player> members = new ArrayList<>();
        private final Party party = mock(Party.class);
        private long closeSignup;

        @BeforeEach
        void startTheManager() {
            items.template(OFFERING, "is_stackable", true);
            when(party.getMemberCount()).thenAnswer(_ -> members.size());
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                    .when(party)
                    .collectMembers(any());
            closeSignup = start() + MANAGER_START + SIGNUP;
        }

        @AfterEach
        void emptyTheWorld() {
            WorldLoopExtension.runInPass(() -> known.forEach(World::removeObject));
        }

        @ParameterizedTest
        @MethodSource("rooms")
        void getFestivalForPlayer_shouldFindThePlayersOfEachRoom(int cabal, int room) {
            final Player leader = join();

            final int[] actual = WorldLoopExtension.callInPass(() -> {
                festival.setParticipants(cabal, room, party);
                return festival.getFestivalForPlayer(leader);
            });

            assertThat(actual).containsExactly(cabal, room);
        }

        static Stream<Arguments> rooms() {
            return IntStream.range(0, SevenSignsFestival.FESTIVAL_COUNT)
                    .boxed()
                    .flatMap(room -> Stream.of(
                            argumentSet("Dawn " + room, SevenSigns.CABAL_DAWN, room),
                            argumentSet("Dusk " + room, SevenSigns.CABAL_DUSK, room)));
        }

        @Test
        void getFestivalForPlayer_shouldFindNoRoom_whenThePlayerIsNotSignedUp() {
            final Player stranger = player();

            assertThat(WorldLoopExtension.callInPass(() -> festival.getFestivalForPlayer(stranger)))
                    .containsExactly(-1, -1);
        }

        @Test
        void festivalEnd_shouldMoveNobodyAgain_whenThePartySurrendered() {
            final List<Player> signedUp = List.of(join(), join(), join());
            enterTheRoom();

            WorldLoopExtension.runInPass(() -> festival.updateParticipants(signedUp.getFirst(), null));
            at(closeSignup + LENGTH);

            assertThat(moves).containsExactlyInAnyOrderElementsOf(broughtBack(signedUp));
            assertThat(WorldLoopExtension.callInPass(() -> festival.getPreviousParticipants(DAWN, 0)))
                    .as("who may register the score")
                    .isEqualTo(handles(signedUp));
        }

        @Test
        void festivalEnd_shouldBringBackWhoIsStillInTheRoom_whenOneLeftBefore() {
            final List<Player> signedUp = List.of(join(), join(), join());
            enterTheRoom();

            leave(signedUp.getLast());
            assertThat(moves).as("when one left").isEqualTo(broughtBack(List.of(signedUp.getLast())));
            at(closeSignup + LENGTH);

            assertThat(moves).containsExactlyInAnyOrderElementsOf(broughtBack(signedUp));
            verify(signedUp.getFirst()).tell(ServerText.FESTIVAL_ENDED);
            verify(signedUp.getLast(), never()).tell(ServerText.FESTIVAL_ENDED);
        }

        @Test
        void updateParticipants_shouldKeepWhoSignedUp_inTheOrderOfTheParty() {
            final Player leader = join();
            final Player second = join();
            final Player third = join();
            signUpTheParty();
            join();

            Collections.swap(members, 0, 1);
            leave(third);

            assertThat(participants()).isEqualTo(handles(List.of(second, leader)));
        }

        @Test
        void updateParticipants_shouldMoveOnlyWhoSignedUp_whenSomebodyJoinedDuringTheFestival() {
            final List<Player> signedUp = List.of(join(), join(), join());
            enterTheRoom();
            join();

            leave(signedUp.getLast());
            assertThat(participants()).isEqualTo(handles(signedUp.subList(0, 2)));
            WorldLoopExtension.runInPass(() -> festival.updateParticipants(signedUp.getFirst(), null));

            assertThat(moves).containsExactlyInAnyOrderElementsOf(broughtBack(signedUp));
        }

        @Test
        void updateParticipants_shouldFreeThePlace_whenNobodyWhoSignedUpIsLeft() {
            final Player leader = join();
            final Player second = join();
            signUpTheParty();
            join();
            join();

            leave(leader);
            leave(second);

            assertThat(participants()).isNull();
        }

        @Test
        void setParticipants_shouldTakeTheMembersOfNow_whenThePartySignsUpAgain() {
            join();
            join();
            signUpTheParty();
            join();

            signUpTheParty();

            assertThat(participants()).isEqualTo(handles(members));
        }

        @Test
        void updateParticipants_shouldFreeThePlace_whenThePartyBreaksUpBeforeTheFestival() {
            final Player leader = join();
            final Player second = join();
            signUpTheParty();

            leave(second);

            assertThat(participants()).isNull();
            assertThat(WorldLoopExtension.callInPass(() -> festival.isParticipant(leader)))
                    .as("the last one signed up")
                    .isFalse();
        }

        @Test
        void updateParticipants_shouldBringBothBackOnce_whenThePartyBreaksUpDuringTheFestival() {
            final List<Player> signedUp = List.of(join(), join());
            enterTheRoom();

            leave(signedUp.getLast());
            assertThat(moves).as("when the party broke up").containsExactlyInAnyOrderElementsOf(broughtBack(signedUp));
            at(closeSignup + LENGTH);

            assertThat(moves).as("after the festival").hasSize(2);
        }

        @Test
        void updateParticipants_shouldKeepThePlace_whenTwoAreLeft() {
            join();
            join();
            final Player third = join();
            signUpTheParty();

            leave(third);

            assertThat(participants()).isEqualTo(handles(members));
        }

        @Test
        void cycle_shouldWaitAnotherSignup_whenTheOnlyPartyBrokeUp() {
            final long retry = closeSignup + CYCLE - SIGNUP;
            join();
            final Player second = join();
            signUpTheParty();
            leave(second);

            at(closeSignup + 1);
            assertThat(initialized()).as("when the sign-up closes").isFalse();
            signUp();
            at(retry);

            assertThat(initialized()).as("after another sign-up").isTrue();
        }

        private void enterTheRoom() {
            signUpTheParty();
            at(closeSignup);
            assertThat(moves).as("taken into the room").hasSameSizeAs(members);
            moves.clear();
        }

        private void signUpTheParty() {
            WorldLoopExtension.runInPass(() -> festival.setParticipants(DAWN, 0, party));
        }

        // As Party does it: who leaves is out of the members when the festival is told.
        private void leave(Player player) {
            members.remove(player);
            WorldLoopExtension.runInPass(() -> festival.updateParticipants(player, party));
        }

        private List<Integer> participants() {
            return WorldLoopExtension.callInPass(() -> festival.getParticipants(DAWN, 0));
        }

        private Player join() {
            final Player player = player();
            members.add(player);
            return player;
        }

        private Player player() {
            final int x = 1000 * (known.size() + 1);
            final Player player = WorldLoopExtension.callInPass(() -> {
                final Player created = items.player(80, 80, 1_000_000);
                when(created.getX()).thenReturn(x);
                when(created.getAI()).thenReturn(mock(PlayerAI.class));
                World.addObject(created);
                return created;
            });
            doAnswer(call -> moves.add(
                            new Move(player, call.<ILocational>getArgument(0).getX())))
                    .when(player)
                    .teleToLocation(any(ILocational.class), anyBoolean());
            doAnswer(_ -> moves.add(new Move(player, TOWN))).when(player).teleToLocation(any(TeleportWhereType.class));
            known.add(player);
            return player;
        }

        private static List<Move> broughtBack(List<Player> players) {
            return players.stream()
                    .map(player -> new Move(player, player.getX()))
                    .toList();
        }

        private static List<Integer> handles(List<Player> players) {
            return players.stream().map(Player::getObjectId).toList();
        }
    }

    @Nested
    class Cycle {
        @Test
        void cycle_shouldRunEveryStageOnItsTimer_whenParticipantsSignedUp() {
            final long closeSignup = start() + MANAGER_START + SIGNUP;
            signUp();

            at(closeSignup - 1);
            assertThat(initialized()).isFalse();
            at(closeSignup);
            assertThat(initialized()).isTrue();
            final int witch = spawns.constructed().size();

            at(closeSignup + FIRST_SPAWN - 1);
            assertThat(inProgress()).isFalse();
            assertThat(spawns.constructed()).hasSize(witch);
            at(closeSignup + FIRST_SPAWN);
            assertThat(inProgress()).isTrue();
            final int primary = spawns.constructed().size();
            assertThat(primary).isGreaterThan(witch);

            at(closeSignup + SECOND_SPAWN - 1);
            assertThat(spawns.constructed()).hasSize(primary);
            at(closeSignup + SECOND_SPAWN);
            final int archers = spawns.constructed().size();
            assertThat(archers).isGreaterThan(primary);

            at(closeSignup + CHEST_SPAWN - 1);
            assertThat(spawns.constructed()).hasSize(archers);
            at(closeSignup + CHEST_SPAWN);
            assertThat(spawns.constructed().size()).isGreaterThan(archers);

            at(closeSignup + LENGTH - 1);
            assertThat(inProgress()).isTrue();
            at(closeSignup + LENGTH);
            assertThat(inProgress()).isFalse();
            assertThat(initialized()).isFalse();
            assertThat(festival.duskFestivalParticipants).isEmpty();
        }

        @Test
        void cycle_shouldWaitAnotherSignup_whenNobodySignedUp() {
            final long closeSignup = start() + MANAGER_START + SIGNUP;
            final long retry = closeSignup + CYCLE - SIGNUP;

            at(closeSignup + 1);
            signUp();
            at(retry - 1);
            assertThat(initialized()).isFalse();

            at(retry);
            assertThat(initialized()).isTrue();
        }

        @Test
        void cycle_shouldEndWithTheCompetition_whenItWaitsForASignup() {
            final long retry = start() + MANAGER_START + CYCLE;
            at(retry - 1);

            WorldLoopExtension.runInPass(
                    () -> festival.getFestivalManagerSchedule().cancel(false));
            when(signs.isCompetitionPeriod()).thenReturn(false);
            at(retry);
            when(signs.isCompetitionPeriod()).thenReturn(true);
            signUp();
            at(retry + CYCLE - SIGNUP);

            assertThat(initialized()).as("in the next competition").isFalse();
        }

        @Test
        void startFestivalManager_shouldEndTheManagerBefore() {
            start();
            final ScheduledFuture<?> before = festival.managerScheduledTask;

            start();

            assertThat(before.isCancelled()).isTrue();
        }
    }

    @Nested
    class NextFestivalFits {
        private static final long FIRST_FESTIVAL = MANAGER_START + SIGNUP;
        private static final long SECOND_FESTIVAL = FIRST_FESTIVAL + CYCLE - SIGNUP;

        @ParameterizedTest
        @CsvSource({"0, true", "-1, false"})
        void nextFestivalFits_shouldAskWhetherTheFestivalEndsWithinTheCompetition(long spare, boolean expected) {
            start();
            competitionEndsIn(FIRST_FESTIVAL + LENGTH + spare);

            assertThat(nextFestivalFits()).isEqualTo(expected);
        }

        @Test
        void nextFestivalFits_shouldBeFalse_outsideTheCompetition() {
            start();
            when(signs.isCompetitionPeriod()).thenReturn(false);

            assertThat(nextFestivalFits()).isFalse();
        }

        @ParameterizedTest
        @CsvSource({"0, true", "-1, false"})
        void cycle_shouldStartTheSecondFestival_onlyWhenItFits(long spare, boolean expected) {
            final long started = start();
            competitionEndsIn(SECOND_FESTIVAL + LENGTH + spare);
            at(started + FIRST_FESTIVAL + 1);

            signUp();
            at(started + SECOND_FESTIVAL);

            assertThat(initialized()).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({
            "0, The next festival will begin in 22 minute(s).",
            "-1, Festivals will resume in the next period of competition."
        })
        void getTimeToNextFestivalStr_shouldNameTheMinutes_onlyWhenAFestivalFits(long spare, String expected) {
            start();
            competitionEndsIn(FIRST_FESTIVAL + LENGTH + spare);

            assertThat(WorldLoopExtension.<String>callInPass(festival::getTimeToNextFestivalStr))
                    .contains(expected);
        }

        private void competitionEndsIn(long millis) {
            final long end = now + millis;
            when(signs.getMilliToPeriodChange())
                    .thenAnswer(_ -> end - WorldPartition.loop().gameNow());
        }

        private boolean nextFestivalFits() {
            return WorldLoopExtension.callInPass(festival::nextFestivalFits);
        }
    }

    @Nested
    class LateTick {
        @Test
        void run_shouldStartTheNextCycleWhenTheFestivalEnds_whenATickCameDuringIt() {
            final long end = festivalOverlappingTheNextTick();
            signUp();

            at(end + SIGNUP - 1);
            assertThat(initialized()).isFalse();
            at(end + SIGNUP);
            assertThat(initialized()).isTrue();
        }

        @Test
        void run_shouldDropTheLateTick_whenTheManagerWasCancelled() {
            final long end = festivalOverlappingTheNextTick(
                    () -> festival.getFestivalManagerSchedule().cancel(false));
            signUp();

            at(end + SIGNUP);

            assertThat(initialized()).isFalse();
        }

        private long festivalOverlappingTheNextTick() {
            return festivalOverlappingTheNextTick(() -> {});
        }

        // Nobody signs up in time, so the festival starts on the retry, which falls on the next tick: that tick
        // comes while the cycle runs. Returns when that festival ends.
        private long festivalOverlappingTheNextTick(Runnable whileRunning) {
            final long closeSignup = start() + MANAGER_START + SIGNUP;
            final long retry = closeSignup + CYCLE - SIGNUP;
            final long end = retry + LENGTH;
            at(closeSignup + 1);
            signUp();
            at(retry);
            assertThat(initialized()).isTrue();
            WorldLoopExtension.runInPass(whileRunning);
            at(end);
            assertThat(initialized()).isFalse();
            return end;
        }
    }

    private void knowCharacters(Map<Integer, UUID> characters) {
        final IdManager ids = mock(IdManager.class);
        characters.forEach((handle, id) -> {
            when(ids.findId(handle)).thenReturn(Optional.of(id));
            when(ids.handleOf(id)).thenReturn(handle);
        });
        final MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
        idBridge.when(IdManager::getInstance).thenReturn(ids);
        bridges.add(idBridge);
        final MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class);
        names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));
        bridges.add(names);
    }

    private boolean initialized() {
        return WorldLoopExtension.callInPass(festival::isFestivalInitialized);
    }

    private boolean inProgress() {
        return WorldLoopExtension.callInPass(festival::isFestivalInProgress);
    }

    private long start() {
        final AtomicReference<Long> started = new AtomicReference<>();
        WorldLoopExtension.runInPass(() -> {
            festival.startFestivalManager();
            started.set(WorldPartition.loop().gameNow());
        });
        now = started.get();
        return now;
    }

    // A stage schedules the next from the time of its pass, so passes run every second, as a live loop runs them
    // well within its timer deadlines; a second pass at a time runs a stage scheduled without delay.
    private void at(long time) {
        while (now < time) {
            final long step = Math.min(STEP, time - now);
            WorldLoopExtension.passAfter(Duration.ofMillis(step));
            WorldLoopExtension.passAfter(Duration.ZERO);
            now += step;
        }
    }

    private void signUp() {
        WorldLoopExtension.runInPass(() -> festival.duskFestivalParticipants.put(0, new ArrayList<>()));
    }
}
