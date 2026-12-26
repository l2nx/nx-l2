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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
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
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.managers.games.KrateisCubeManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.minigame.view.MatchScoresShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.List;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateiArenaTest {
    private static final Location WAITING = new Location(1, 2, 3);
    private static final Location BATTLE = new Location(4, 5, 6);
    private static final Duration MATCH = Duration.ofMinutes(20);

    private MockedStatic<SpawnTable> spawnTables;
    private MockedStatic<KrateisCubeManager> managers;

    @BeforeEach
    void stubSpawns() {
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        managers = mockStatic(KrateisCubeManager.class);
        managers.when(KrateisCubeManager::getInstance).thenReturn(mock(KrateisCubeManager.class));
    }

    // The tests share a loop, and one of them counts its timers.
    @AfterEach
    void letTheCountdownToTheMatchEnd() {
        passSeconds(11);
    }

    @AfterEach
    void releaseSpawns() {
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
            final AccessLevel access = mock(AccessLevel.class);
            when(access.allowFixedRes()).thenReturn(true);
            final Player player = fallen();
            when(player.getAccessLevel()).thenReturn(access);
            final KrateiArena arena = arenaWith(player, player());

            final Set<RestartPoint> actual;
            try (MockedStatic<Health> _ = mockStatic(Health.class)) {
                actual = WorldLoopExtension.callInPass(() -> {
                    gather(arena);
                    arena.startEvent();
                    arena.removePlayer(player);
                    return RestartPoints.offer(player).restartPoints();
                });
            }

            assertThat(actual).contains(RestartPoint.TOWN);

            WorldLoopExtension.passAfter(MATCH);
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
    }

    @Nested
    class AddRegisterPlayer {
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

            WorldLoopExtension.passAfter(MATCH);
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
        final StatSet params = new StatSet();
        params.set("respawnTime", 10);
        params.set("doorRotationTime", 20);
        params.set("watcherRotationTime", 20);
        params.set("minPoints", 1);
        params.set("pointPerPlayer", 10);
        return WorldLoopExtension.callInPass(() -> {
            final KrateiArena arena = new KrateiArena(1, 0, 70, 85, 2, 40);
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

    private static Player fallen() {
        final Player player = player();
        when(player.isDead()).thenReturn(true);
        return player;
    }

    private static Player player() {
        final Player player = mock(Player.class);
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
