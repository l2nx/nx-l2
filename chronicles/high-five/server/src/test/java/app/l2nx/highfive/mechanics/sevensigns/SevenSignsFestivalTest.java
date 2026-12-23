/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.FeatureConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.FestivalMonster;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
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
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.util.Streamable;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FeatureConfig")
@ResourceLock("SevenSignsFestival")
class SevenSignsFestivalTest {
    private static final long MANAGER_START = 120_000;
    private static final long CYCLE = 2_280_000;
    private static final long LENGTH = 1_080_000;
    private static final long FIRST_SPAWN = 120_000;
    private static final long FIRST_SWARM = 300_000;
    private static final long SECOND_SPAWN = 540_000;
    private static final long SECOND_SWARM = 720_000;
    private static final long CHEST_SPAWN = 900_000;
    private static final long STEP = 1000;
    private static final int RESTORED_CYCLE = 7;
    private static final int OFFERING = 5901;
    private static final int PARTICIPANT = 0x10000001;
    private static final UUID PARTICIPANT_ID = UUID.randomUUID();
    private static final UUID SEVEN_SIGNS_ID = AggregateIds.named(SevenSignsAggregate.TYPE);
    private static final UUID FESTIVAL_ID = AggregateIds.named(SevenSignsFestivalAggregate.TYPE);

    private final long[] savedConfig = new long[8];
    private final SevenSignsFestivalScoreRepository scores = mock(SevenSignsFestivalScoreRepository.class);
    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final DataAccessStrategy updates = mock(DataAccessStrategy.class);
    private final SevenSigns signs = mock(SevenSigns.class);
    private final HeldItems items = new HeldItems();
    private MockedStatic<SevenSigns> sevenSigns;
    private MockedStatic<SpawnTable> spawnTables;
    private MockedConstruction<Spawn> spawns;
    private SevenSignsFestival festival;
    private long signupDelay;
    private long now;

    @BeforeEach
    void startFestival() {
        items.template(Inventory.ANCIENT_ADENA_ID, "is_stackable", true);
        saveConfig();
        configure();
        when(signs.getMilliToPeriodChange()).thenReturn(Long.MAX_VALUE);
        sevenSigns = mockStatic(SevenSigns.class);
        sevenSigns.when(SevenSigns::getInstance).thenReturn(signs);
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        final FestivalMonster monster = mock(FestivalMonster.class, RETURNS_DEEP_STUBS);
        spawns = mockConstruction(
                Spawn.class, (spawn, context) -> when(spawn.doSpawn()).thenReturn(monster));
        signupDelay = signupDelay();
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
        restoreConfig();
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

        private final List<MockedStatic<?>> bridges = new ArrayList<>();

        @BeforeEach
        void bindNames() {
            final IdManager ids = mock(IdManager.class);
            when(ids.findId(PARTICIPANT)).thenReturn(Optional.of(PARTICIPANT_ID));
            when(ids.handleOf(PARTICIPANT_ID)).thenReturn(PARTICIPANT);
            final MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
            idBridge.when(IdManager::getInstance).thenReturn(ids);
            bridges.add(idBridge);
            final MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class);
            names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));
            bridges.add(names);
        }

        @AfterEach
        void releaseNames() {
            bridges.forEach(MockedStatic::close);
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
    class Cycle {
        @Test
        void cycle_shouldRunEveryStageOnItsTimer_whenParticipantsSignedUp() {
            final long closeSignup = start() + MANAGER_START + signupDelay;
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
            final long closeSignup = start() + MANAGER_START + signupDelay;
            final long retry = closeSignup + Math.max(0, CYCLE - signupTime());

            at(closeSignup + 1);
            signUp();
            at(retry - 1);
            assertThat(initialized()).isFalse();

            at(retry);
            assertThat(initialized()).isTrue();
        }
    }

    @Nested
    class LateTick {
        @Test
        void run_shouldStartTheNextCycleWhenTheFestivalEnds_whenATickCameDuringIt() {
            final long end = festivalOverlappingTheNextTick();
            signUp();

            at(end + signupDelay - 1);
            assertThat(initialized()).isFalse();
            at(end + signupDelay);
            assertThat(initialized()).isTrue();
        }

        @Test
        void run_shouldDropTheLateTick_whenTheManagerWasCancelled() {
            final long end = festivalOverlappingTheNextTick(
                    () -> festival.getFestivalManagerSchedule().cancel(false));
            signUp();

            at(end + signupDelay);

            assertThat(initialized()).isFalse();
        }

        private long festivalOverlappingTheNextTick() {
            return festivalOverlappingTheNextTick(() -> {});
        }

        // Nobody signs up in time, so the festival starts on the retry, which falls on the next tick: that tick
        // comes while the cycle runs. Returns when that festival ends.
        private long festivalOverlappingTheNextTick(Runnable whileRunning) {
            final long closeSignup = start() + MANAGER_START + signupDelay;
            final long retry = closeSignup + CYCLE - signupTime();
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

    private boolean initialized() {
        return WorldLoopExtension.callInPass(festival::isFestivalInitialized);
    }

    private boolean inProgress() {
        return WorldLoopExtension.callInPass(festival::isFestivalInProgress);
    }

    private static long signupTime() {
        return WorldLoopExtension.callInPass(SevenSignsFestival::festivalSignupTime);
    }

    // A negative signup time runs the close at once.
    private static long signupDelay() {
        return Math.max(0, signupTime());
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

    private static void configure() {
        FeatureConfig.ALT_FESTIVAL_MANAGER_START = MANAGER_START;
        FeatureConfig.ALT_FESTIVAL_CYCLE_LENGTH = CYCLE;
        FeatureConfig.ALT_FESTIVAL_LENGTH = LENGTH;
        FeatureConfig.ALT_FESTIVAL_FIRST_SPAWN = FIRST_SPAWN;
        FeatureConfig.ALT_FESTIVAL_FIRST_SWARM = FIRST_SWARM;
        FeatureConfig.ALT_FESTIVAL_SECOND_SPAWN = SECOND_SPAWN;
        FeatureConfig.ALT_FESTIVAL_SECOND_SWARM = SECOND_SWARM;
        FeatureConfig.ALT_FESTIVAL_CHEST_SPAWN = CHEST_SPAWN;
    }

    private void saveConfig() {
        savedConfig[0] = FeatureConfig.ALT_FESTIVAL_MANAGER_START;
        savedConfig[1] = FeatureConfig.ALT_FESTIVAL_CYCLE_LENGTH;
        savedConfig[2] = FeatureConfig.ALT_FESTIVAL_LENGTH;
        savedConfig[3] = FeatureConfig.ALT_FESTIVAL_FIRST_SPAWN;
        savedConfig[4] = FeatureConfig.ALT_FESTIVAL_FIRST_SWARM;
        savedConfig[5] = FeatureConfig.ALT_FESTIVAL_SECOND_SPAWN;
        savedConfig[6] = FeatureConfig.ALT_FESTIVAL_SECOND_SWARM;
        savedConfig[7] = FeatureConfig.ALT_FESTIVAL_CHEST_SPAWN;
    }

    private void restoreConfig() {
        FeatureConfig.ALT_FESTIVAL_MANAGER_START = savedConfig[0];
        FeatureConfig.ALT_FESTIVAL_CYCLE_LENGTH = savedConfig[1];
        FeatureConfig.ALT_FESTIVAL_LENGTH = savedConfig[2];
        FeatureConfig.ALT_FESTIVAL_FIRST_SPAWN = savedConfig[3];
        FeatureConfig.ALT_FESTIVAL_FIRST_SWARM = savedConfig[4];
        FeatureConfig.ALT_FESTIVAL_SECOND_SPAWN = savedConfig[5];
        FeatureConfig.ALT_FESTIVAL_SECOND_SWARM = savedConfig[6];
        FeatureConfig.ALT_FESTIVAL_CHEST_SPAWN = savedConfig[7];
    }
}
