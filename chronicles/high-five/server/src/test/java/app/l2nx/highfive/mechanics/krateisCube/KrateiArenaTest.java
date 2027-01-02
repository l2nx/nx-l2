/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.krateisCube;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.RestartPoints;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.managers.games.KrateisCubeManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.minigame.view.MatchLeft;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateiArenaTest {
    private static final Location WAITING = new Location(1, 2, 3);
    private static final Location BATTLE = new Location(4, 5, 6);
    private static final Duration MATCH = Duration.ofMinutes(20);
    private static final double EXP = 1800;
    private static final double SP = 180;
    private static final int COINS = 13067;

    private MockedStatic<SpawnTable> spawnTables;
    private MockedStatic<KrateisCubeManager> managers;

    @BeforeEach
    void stubSpawns() {
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        managers = mockStatic(KrateisCubeManager.class);
        managers.when(KrateisCubeManager::getInstance).thenReturn(mock(KrateisCubeManager.class));
    }

    // The tests share a loop, and one of them counts its timers: the match and its countdowns come to their end.
    @AfterEach
    void endTheMatchAndReleaseSpawns() {
        WorldLoopExtension.passAfter(MATCH);
        passSeconds(11);
        managers.close();
        spawnTables.close();
    }

    @Nested
    class RemovePlayer {
        @Test
        void removePlayer_shouldEndTheEntry_onlyForARegisteredPlayer() {
            final Player player = mock(Player.class);

            WorldLoopExtension.runInPass(() -> {
                final KrateiArena arena = new KrateiArena(1, 0, 70, 85, 2, 40);
                final KrateiArena other = new KrateiArena(2, 0, 70, 85, 2, 40);
                arena.addRegisterPlayer(player);

                assertThat(other.removePlayer(player)).isFalse();
                assertThat(KrateiCube.arenaOf(player)).isSameAs(arena);

                assertThat(arena.removePlayer(player)).isTrue();
                assertThat(KrateiCube.arenaOf(player)).isNull();
            });
        }

        @Test
        void removePlayer_shouldTakeTheRegistrationBack_whileAMatchRuns() {
            final Player next = player();
            final KrateiArena arena = arenaWith(player(), player());

            WorldLoopExtension.runInPass(() -> {
                gather(arena);
                arena.addRegisterPlayer(next);

                assertThat(arena.removePlayer(next)).isTrue();

                assertThat(KrateiCube.arenaOf(next)).isNull();
                assertThat(arena.addRegisterPlayer(next)).isTrue();
            });
        }

        @Test
        void removePlayer_shouldOpenTheWayToTownAgain_whenTheMatchHasStarted() {
            final Player player = fallen();
            mayReviveAnywhere(player);
            final KrateiArena arena = arenaWith(player, player());

            try (MockedStatic<Health> _ = mockStatic(Health.class)) {
                WorldLoopExtension.runInPass(() -> {
                    gather(arena);
                    arena.startEvent();
                    arena.removePlayer(player);
                });
            }

            assertThat(restartPointsOf(player)).contains(RestartPoint.TOWN);
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldTakeThePlayerOutOfTheArena() {
            final Player player = mock(Player.class);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final KrateiArena arena = new KrateiArena(1, 0, 70, 85, 2, 40);
                arena.addRegisterPlayer(player);
                new KrateiCube().leaving(player);
                return arena.removePlayer(player);
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class Gather {
        @Test
        void gather_shouldMakePlayersOfThoseRegistered_inTheOrderOfRegistration() {
            final Player first = player();
            final Player second = player();
            final Player third = player();
            final RecordingPort port = new RecordingPort();
            when(third.getPort()).thenReturn(port);
            final KrateiArena arena = arenaWith(first, second, third);
            assertThat(isPlaying(arena, first)).isFalse();

            assertThat(tryToGather(arena)).isTrue();
            passSeconds(1);

            assertThat(isPlaying(arena, first)).isTrue();
            final InOrder order = inOrder(first, second, third);
            order.verify(first).teleToLocation(WAITING, true);
            order.verify(second).teleToLocation(WAITING, true);
            order.verify(third).teleToLocation(WAITING, true);
            assertThat(port.events())
                    .contains(MessageShown.builder(MessageKey.THE_MATCH_WILL_START_IN_S1_SECOND_S)
                            .number(10)
                            .build());
        }

        @Test
        void gather_shouldTakeWhoIsTooFarAwayOffTheList() {
            final Player far = farAway();
            final Player near = player();
            final KrateiArena arena = arenaWith(far, near, player());

            assertThat(tryToGather(arena)).isTrue();

            assertThat(isPlaying(arena, near)).isTrue();
            assertThat(isPlaying(arena, far)).isFalse();
            assertThat(arenaOf(far)).isNull();
            verify(far, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        @Test
        void gather_shouldKeepTheLastOneRegistered_whenNobodyElseHasCome() {
            final Player far = farAway();
            final Player near = player();
            final KrateiArena arena = arenaWith(far, near);

            assertThat(tryToGather(arena)).isFalse();

            assertThat(arenaOf(far)).isNull();
            assertThat(arenaOf(near)).isSameAs(arena);
            assertThat(isPlaying(arena, near)).isFalse();
            verify(near, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        @Test
        void gather_shouldLeaveEverybodyRegistered_whenTooFewAre() {
            final Player far = farAway();
            final KrateiArena arena = arenaWith(far);

            assertThat(tryToGather(arena)).isFalse();

            assertThat(arenaOf(far)).isSameAs(arena);
        }

        @Test
        void gather_shouldMoveEverybodyInTheirTurn_whenAnotherCrowdHasTheTime() {
            final Player first = player();
            final Player second = player();
            final Player leaver = player();
            final KrateiArena arena = arenaWith(first, leaver, second);

            try (BusyMassWork others = new BusyMassWork()) {
                assertThat(tryToGather(arena)).isTrue();
                verify(first, never()).teleToLocation(any(Location.class), anyBoolean());
                WorldLoopExtension.runInPass(() -> arena.removePlayer(leaver));

                others.end();
            }

            final InOrder order = inOrder(first, second);
            order.verify(first).teleToLocation(WAITING, true);
            order.verify(second).teleToLocation(WAITING, true);
            verify(leaver, never()).teleToLocation(any(Location.class), anyBoolean());
        }

        private static boolean isPlaying(KrateiArena arena, Player player) {
            return WorldLoopExtension.<Boolean>callInPass(() -> arena.isPlaying(player));
        }

        private static KrateiArena arenaOf(Player player) {
            return WorldLoopExtension.callInPass(() -> KrateiCube.arenaOf(player));
        }

        private static Player farAway() {
            final Player player = player();
            when(player.isInsideRadius3D(any(), anyInt())).thenReturn(false);
            return player;
        }
    }

    @Nested
    class StartEvent {
        private MockedStatic<Health> health;

        @BeforeEach
        void stubHealth() {
            health = mockStatic(Health.class);
        }

        @AfterEach
        void releaseHealth() {
            health.close();
        }

        @Test
        void startEvent_shouldMoveEverybodyInTheirTurn_whenAnotherCrowdHasTheTime() {
            final Player first = player();
            final Player second = player();
            final Player leaver = player();
            final KrateiArena arena = arenaWith(first, leaver, second);
            WorldLoopExtension.runInPass(() -> gather(arena));

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(arena::startEvent);
                verify(first, never()).teleToLocation(BATTLE, true);
                WorldLoopExtension.runInPass(() -> arena.removePlayer(leaver));

                others.end();
            }

            final InOrder order = inOrder(first, second);
            order.verify(first).teleToLocation(BATTLE, true);
            order.verify(first).tell(any(MatchScoresShown.class));
            order.verify(second).teleToLocation(BATTLE, true);
            verify(leaver, never()).teleToLocation(BATTLE, true);
        }

        @Test
        void startEvent_shouldBeginTheMatchForEverybodyAtOnce_whenTheLastOneIsIn() {
            final Door door = mock(Door.class);
            final Player first = player();
            final Player last = player();
            final KrateiArena arena = arenaWith(first, last);
            final List<Boolean> activeBeforeTheLast = new ArrayList<>();
            doAnswer(_ -> {
                        arena.addPoints(first, true);
                        activeBeforeTheLast.add(arena.isActiveNow());
                        return null;
                    })
                    .when(last)
                    .teleToLocation(BATTLE, true);
            WorldLoopExtension.runInPass(() -> {
                arena.addDoorA(mock(Door.class));
                arena.addDoorB(door);
                gather(arena);
            });

            try (MockedStatic<Doors> doors = mockStatic(Doors.class);
                    BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(arena::startEvent);
                assertThat(isActive(arena)).isFalse();

                others.end();

                assertThat(activeBeforeTheLast).containsExactly(false);
                final InOrder order = inOrder(last, Doors.class);
                order.verify(last).teleToLocation(BATTLE, true);
                order.verify(doors, () -> Doors.open(door));
                WorldLoopExtension.runInPass(() -> {
                    assertThat(arena.getPoints(first)).isZero();
                    arena.addPoints(first, true);
                    assertThat(arena.getPoints(first)).isEqualTo(10);
                });

                WorldLoopExtension.passAfter(MATCH.minusMillis(1));
                assertThat(isActive(arena)).isTrue();
                WorldLoopExtension.passAfter(Duration.ofMillis(1));
                assertThat(isActive(arena)).isFalse();
            }
        }

        @Test
        void startEvent_shouldBringWatchersThatOnlyStandThere_andTheOtherKindAtEachChange() {
            final KrateiArena arena = arenaWith();
            final NpcData npcs = mock(NpcData.class);
            when(npcs.getTemplate(anyInt())).thenReturn(mock(NpcTemplate.class));
            final List<Object> kinds = new ArrayList<>();
            final List<Npc> watchers = new ArrayList<>();
            try (MockedStatic<NpcData> npcData = mockStatic(NpcData.class);
                    MockedConstruction<Spawn> spawns = mockConstruction(Spawn.class, (spawn, made) -> {
                        final Npc watcher = mock(Npc.class);
                        kinds.add(made.arguments().getFirst());
                        watchers.add(watcher);
                        when(spawn.doSpawn(false)).thenReturn(watcher);
                    })) {
                npcData.when(NpcData::getInstance).thenReturn(npcs);
                WorldLoopExtension.runInPass(() -> {
                    arena.addWatcherLoc(new Location(7, 8, 9, 500));
                    arena.startEvent();
                });
                passSeconds(40);
                WorldLoopExtension.runInPass(arena::endEvent);

                assertThat(kinds).containsExactly(18_601, 18_602, 18_601);
                assertThat(spawns.constructed()).allSatisfy(spawn -> {
                    verify(spawn).setXYZ(7, 8, 9);
                    verify(spawn).setHeading(500);
                });
            }
            assertThat(watchers).allSatisfy(watcher -> {
                verify(watcher).disableCoreAI(true);
                verify(watcher).setImmobilized(true);
                verify(watcher).deleteMe();
            });
        }

        private static boolean isActive(KrateiArena arena) {
            return WorldLoopExtension.<Boolean>callInPass(arena::isActiveNow);
        }
    }

    @Nested
    class EndEvent {
        @Test
        void endEvent_shouldRaiseTheFallenAndMoveThemOutForGood_whenTheCountdownStillRuns() {
            final Player fallen = fallen();
            final KrateiArena arena = arenaWith(fallen, player());
            WorldLoopExtension.runInPass(() -> {
                gather(arena);
                arena.setRespawnTask(fallen);
            });
            passSeconds(3);

            WorldLoopExtension.runInPass(arena::endEvent);

            final InOrder order = inOrder(fallen);
            order.verify(fallen).doRevive(100.);
            order.verify(fallen).teleToLocation(-70381, -70937, -1428, 0, true);

            clearInvocations(fallen);
            passSeconds(30);
            verifyNoInteractions(fallen);
        }

        @Test
        void endEvent_shouldCloseTheDoorsOnceAndLeaveNoTimer(Loop world) {
            final Door first = mock(Door.class);
            final Door second = mock(Door.class);
            final KrateiArena arena = arenaWith();
            final long idleTimers = world.timers(TimeBase.GAME).size();

            try (MockedStatic<Doors> doors = mockStatic(Doors.class)) {
                WorldLoopExtension.runInPass(() -> {
                    arena.addDoorA(first);
                    arena.addDoorB(second);
                    arena.startEvent();
                });
                WorldLoopExtension.passAfter(MATCH.minusSeconds(1));
                doors.clearInvocations();

                passSeconds(60);

                doors.verify(() -> Doors.close(first));
                doors.verify(() -> Doors.close(second));
                doors.verifyNoMoreInteractions();
            }
            assertThat(world.timers(TimeBase.GAME).size()).isEqualTo(idleTimers);
        }

        @Test
        void endEvent_shouldMoveAndRewardEverybodyInTheirTurn_whenAnotherCrowdHasTheTime() {
            final Player best = player();
            final Player second = player();
            final KrateiArena arena = arenaWith(second, best);
            fight(arena, Map.of(best, 100, second, 60));

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(arena::endEvent);

                verifyStillInside(best);
                verifyStillInside(second);

                others.end();
            }

            final InOrder order = inOrder(best, second);
            verifyMovedOut(order, best);
            order.verify(best).addExpAndSp(5 * EXP, 5 * SP);
            verifyMovedOut(order, second);
            order.verify(second).addExpAndSp(3 * EXP, 3 * SP);
        }

        @Test
        void endEvent_shouldRaiseAndMoveOutOnce_whoDiesWhileWaiting() {
            final Player player = player();
            final KrateiArena arena = arenaWith(player, player());
            fight(arena, Map.of(player, 100));

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    arena.endEvent();
                    MassWork.finish(player);
                    when(player.isDead()).thenReturn(true);
                });
                verifyNeverMovedOut(player);

                others.end();
            }

            final InOrder order = inOrder(player);
            order.verify(player).addExpAndSp(5 * EXP, 5 * SP);
            order.verify(player).doRevive(100.);
            verifyMovedOut(order, player);
            verify(player).addExpAndSp(anyDouble(), anyDouble());
        }

        @Test
        void endEvent_shouldRewardOnceAndNotMove_whoLeavesTheGameWhileWaiting() {
            final Player player = player();
            final KrateiArena arena = arenaWith(player, player());
            fight(arena, Map.of(player, 100));

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    arena.endEvent();
                    MassWork.finish(player);
                    when(player.isOnline()).thenReturn(false);
                });

                others.end();
            }

            verify(player).addExpAndSp(5 * EXP, 5 * SP);
            verifyNeverMovedOut(player);
        }

        @Test
        void endEvent_shouldKeepTheRegistrationForTheNextMatch_whenMadeWhileWaiting() {
            final Player player = player();
            final KrateiArena arena = arenaWith(player, player());
            WorldLoopExtension.runInPass(() -> gather(arena));

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    arena.endEvent();
                    assertThat(arena.addRegisterPlayer(player)).isTrue();
                });

                others.end();
            }

            verifyMovedOut(inOrder(player), player);
            WorldLoopExtension.runInPass(
                    () -> assertThat(KrateiCube.arenaOf(player)).isSameAs(arena));
        }

        @Test
        void endEvent_shouldOpenTheWayToTownAgain_withTheTurnOfThePlayer() {
            final Player player = fallen();
            mayReviveAnywhere(player);
            final KrateiArena arena = arenaWith(player, player());

            try (MockedStatic<Health> _ = mockStatic(Health.class)) {
                WorldLoopExtension.runInPass(() -> {
                    gather(arena);
                    arena.startEvent();
                });
            }
            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(arena::endEvent);
                assertThat(restartPointsOf(player)).doesNotContain(RestartPoint.TOWN);

                others.end();
            }

            assertThat(restartPointsOf(player)).contains(RestartPoint.TOWN);
        }

        @ParameterizedTest(name = "at least {0} points: {1} for the fourth")
        @CsvSource({"1, 2", "50, 0"})
        void endEvent_shouldRewardByRankAndPoints_tiesInTheOrderOfRegistration(int leastPoints, int dueToTheFourth) {
            final Player fifth = player();
            final Player second = player();
            final Player third = player();
            final Player fourth = player();
            final Player first = player();
            final KrateiArena arena = arenaWith(fifth, second, third, fourth, first);
            WorldLoopExtension.runInPass(() -> arena.getParams().set("minPoints", leastPoints));
            fight(arena, Map.of(first, 110, second, 60, third, 60, fourth, 49, fifth, 10));

            WorldLoopExtension.runInPass(arena::endEvent);

            verifyRewarded(first, 6);
            verifyRewarded(second, 3);
            verifyRewarded(third, 2);
            verifyRewarded(fourth, dueToTheFourth);
            verifyRewarded(fifth, 0);
        }

        @Test
        void endEvent_shouldGiveEachKindOfReward() {
            final Player player = player();
            final Clan clan = mock(Clan.class);
            when(player.getClan()).thenReturn(clan);
            final KrateiArena arena = arenaWith(player, player());
            WorldLoopExtension.runInPass(() -> {
                arena.setReward(reward(COINS, 1, true));
                arena.setReward(reward(-100, 7, false));
                arena.setReward(reward(-200, 1, true));
                arena.setReward(reward(-300, 9, false));
            });
            fight(arena, Map.of(player, 100));

            try (MockedStatic<Items> items = mockStatic(Items.class)) {
                WorldLoopExtension.runInPass(() -> {
                    arena.endEvent();
                    assertThat(PcCafePoints.of(player)).isEqualTo(7);
                    assertThat(Fame.of(player)).isEqualTo(9);
                });

                items.verify(() -> Items.grant(ItemProcessType.REWARD, player, COINS, 5, player));
            }
            verify(clan).addReputationScore(5);
        }

        private static void fight(KrateiArena arena, Map<Player, Integer> points) {
            try (MockedStatic<Health> _ = mockStatic(Health.class)) {
                WorldLoopExtension.runInPass(() -> {
                    gather(arena);
                    arena.startEvent();
                    points.forEach((player, earned) -> {
                        for (int point = 0; point < earned; point++) {
                            arena.addPoints(player, false);
                        }
                        clearInvocations(player);
                    });
                });
            }
        }

        private static KrateisReward reward(int id, long amount, boolean byPoints) {
            return KrateisReward.builder()
                    .id(id)
                    .amount(amount)
                    .allowMidifier(byPoints)
                    .build();
        }

        private static void verifyRewarded(Player player, int due) {
            if (due == 0) {
                verify(player, never()).addExpAndSp(anyDouble(), anyDouble());
            } else {
                verify(player).addExpAndSp(due * EXP, due * SP);
            }
        }

        private static void verifyStillInside(Player player) {
            verifyNeverMovedOut(player);
            verify(player, never()).addExpAndSp(anyDouble(), anyDouble());
        }

        private static void verifyMovedOut(InOrder order, Player player) {
            order.verify(player).teleToLocation(-70381, -70937, -1428, 0, true);
            order.verify(player).tell(MatchLeft.INSTANCE);
        }

        private static void verifyNeverMovedOut(Player player) {
            verify(player, never()).teleToLocation(anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean());
        }
    }

    @Nested
    class AddRegisterPlayer {
        @ParameterizedTest(name = "playing: {0}")
        @ValueSource(booleans = {false, true})
        void addRegisterPlayer_shouldRefuseThePlayer_whenInAnotherArena(boolean playing) {
            final Player player = player();
            final KrateiArena arena = arenaWith(player, player());
            final KrateiArena other = arenaWith();

            WorldLoopExtension.runInPass(() -> {
                if (playing) {
                    gather(arena);
                }

                assertThat(other.addRegisterPlayer(player)).isFalse();
                assertThat(KrateiCube.arenaOf(player)).isSameAs(arena);

                new KrateiCube().leaving(player);

                assertThat(arena.removePlayer(player)).isFalse();
                assertThat(other.removePlayer(player)).isFalse();
            });
        }

        @Test
        void addRegisterPlayer_shouldRefuseThePlayer_untilAPlaceIsFree() {
            final Player registered = player();
            final Player third = player();
            final KrateiArena arena = arenaFor(2, registered, player());

            WorldLoopExtension.runInPass(() -> {
                assertThat(arena.addRegisterPlayer(third)).isFalse();
                assertThat(KrateiCube.arenaOf(third)).isNull();

                arena.removePlayer(registered);

                assertThat(arena.addRegisterPlayer(third)).isTrue();
                assertThat(KrateiCube.arenaOf(third)).isSameAs(arena);
            });
        }

        @Test
        void addRegisterPlayer_shouldNotCountWhoPlaysTheRunningMatch() {
            final KrateiArena arena = arenaFor(2, player(), player());

            WorldLoopExtension.runInPass(() -> {
                gather(arena);

                assertThat(arena.addRegisterPlayer(player())).isTrue();
                assertThat(arena.addRegisterPlayer(player())).isTrue();
                assertThat(arena.addRegisterPlayer(player())).isFalse();
            });
        }

        @Test
        void addRegisterPlayer_shouldKeepTheRegistrationForTheNextMatch_whenTheRunningOneEnds() {
            final Player playing = player();
            final Player next = player();
            final KrateiArena arena = arenaWith(playing, player());

            WorldLoopExtension.runInPass(() -> {
                gather(arena);
                arena.addRegisterPlayer(next);
                clearInvocations(next);
                arena.endEvent();
            });

            verifyNoInteractions(next);
            WorldLoopExtension.runInPass(() -> {
                assertThat(KrateiCube.arenaOf(next)).isSameAs(arena);
                arena.addRegisterPlayer(playing);
                gather(arena);
            });
            verify(next).teleToLocation(WAITING, true);
        }

        @Test
        void addRegisterPlayer_shouldShowNothingOfTheRunningMatch() {
            final RecordingPort shownToPlaying = new RecordingPort();
            final RecordingPort shownToNext = new RecordingPort();
            final Player playing = player();
            when(playing.getPort()).thenReturn(shownToPlaying);
            final Player next = player();
            when(next.getPort()).thenReturn(shownToNext);
            final KrateiArena arena = arenaWith(playing, player());

            try (MockedStatic<Health> _ = mockStatic(Health.class)) {
                WorldLoopExtension.runInPass(() -> {
                    gather(arena);
                    arena.startEvent();
                    arena.addRegisterPlayer(next);
                    arena.addPoints(playing, true);
                });
                WorldLoopExtension.passAfter(MATCH.minusSeconds(11));
                passSeconds(11);
            }

            assertThat(shownToPlaying.events())
                    .hasAtLeastOneElementOfType(MatchScoresShown.class)
                    .contains(MessageShown.builder(MessageKey.THE_GAME_WILL_END_IN_S1_SECOND_S_2)
                            .number(10)
                            .build());
            assertThat(shownToNext.events()).isEmpty();
            verify(next, never()).tell(any(ViewEvent.class));
        }
    }

    @Nested
    class SetRespawnTask {
        @ParameterizedTest(name = "started: {0}")
        @ValueSource(booleans = {false, true})
        void setRespawnTask_shouldRaiseThePlayerInTheWaitingRoom_whenTheArenaIsTakenByAMatch(boolean started) {
            final Player fallen = fallen();
            final KrateiArena arena = arenaWith(fallen, player());

            try (MockedStatic<Health> _ = mockStatic(Health.class)) {
                WorldLoopExtension.runInPass(() -> {
                    gather(arena);
                    if (started) {
                        arena.startEvent();
                    }
                    arena.setRespawnTask(fallen);
                });
                passSeconds(30);
            }

            final InOrder order = inOrder(fallen);
            order.verify(fallen).doRevive(100.);
            order.verify(fallen).teleToLocation(WAITING, true);
        }

        @Test
        void setRespawnTask_shouldLeaveThePlayerAlone_whenThePlayerHasLeftTheArena() {
            final Player fallen = fallen();
            final KrateiArena arena = arenaWith(fallen, player());
            WorldLoopExtension.runInPass(() -> {
                gather(arena);
                clearInvocations(fallen);
                arena.setRespawnTask(fallen);
            });
            passSeconds(3);

            WorldLoopExtension.runInPass(() -> arena.removePlayer(fallen));
            passSeconds(30);

            verifyNeitherRaisedNorMoved(fallen);
        }

        @Test
        void setRespawnTask_shouldLeaveThePlayerAlone_whenThePlayersAreNotGatheredYet() {
            final Player fallen = fallen();
            final KrateiArena arena = arenaWith(fallen, player());

            WorldLoopExtension.runInPass(() -> arena.setRespawnTask(fallen));
            passSeconds(30);

            verifyNeitherRaisedNorMoved(fallen);
        }

        @Test
        void setRespawnTask_shouldLeaveThePlayerAlone_whenThePlayerIsRegisteredForTheNextMatch() {
            final Player fallen = fallen();
            final KrateiArena arena = arenaWith(player(), player());
            WorldLoopExtension.runInPass(() -> {
                gather(arena);
                arena.addRegisterPlayer(fallen);
                arena.setRespawnTask(fallen);
            });

            passSeconds(30);

            verifyNeitherRaisedNorMoved(fallen);
        }

        private static void verifyNeitherRaisedNorMoved(Player player) {
            verify(player, never()).doRevive(anyDouble());
            verify(player, never()).teleToLocation(any(Location.class), anyBoolean());
        }
    }

    private static KrateiArena arenaWith(Player... players) {
        return arenaFor(40, players);
    }

    private static KrateiArena arenaFor(int maxPlayers, Player... players) {
        final StatSet params = new StatSet();
        params.set("respawnTime", 10);
        params.set("doorRotationTime", 20);
        params.set("watcherRotationTime", 20);
        params.set("minPoints", 1);
        params.set("pointPerPlayer", 10);
        params.set("pointPerMob", 1);
        params.set("expModifier", (int) EXP);
        params.set("spModifier", (int) SP);
        return WorldLoopExtension.callInPass(() -> {
            final KrateiArena arena = new KrateiArena(1, 0, 70, 85, 2, maxPlayers);
            arena.addParam(params);
            arena.addWaitLoc(WAITING);
            arena.addBattleLoc(BATTLE);
            List.of(players).forEach(arena::addRegisterPlayer);
            return arena;
        });
    }

    private static void gather(KrateiArena arena) {
        assertThat(arena.gather(mock(Npc.class))).isTrue();
    }

    private static boolean tryToGather(KrateiArena arena) {
        return WorldLoopExtension.<Boolean>callInPass(() -> arena.gather(mock(Npc.class)));
    }

    private static void mayReviveAnywhere(Player player) {
        final AccessLevel access = mock(AccessLevel.class);
        when(access.allowFixedRes()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(access);
    }

    private static Set<RestartPoint> restartPointsOf(Player player) {
        return WorldLoopExtension.callInPass(() -> RestartPoints.offer(player).restartPoints());
    }

    private static Player fallen() {
        final Player player = player();
        when(player.isDead()).thenReturn(true);
        return player;
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.isOnline()).thenReturn(true);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.getEffectList()).thenReturn(mock(EffectList.class));
        when(player.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        return player;
    }

    private static void passSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }
    }
}
