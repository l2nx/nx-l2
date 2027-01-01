/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.undergroundColiseum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.teleport.ReturnPlace;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.UNDERGROUND_COLISEUM")
@ResourceLock("GameSettings.FAME")
class UCArenaTest {
    private static final int CURATOR = 32377;
    private static final int TOWER = 32378;
    private static final int PARTY_SIZE = 7;
    /** Each win in a row after the first one raises it. */
    private static final UCReward FAME =
            UCReward.builder().id(-300).amount(100).allowMidifier(true).build();

    private static final int CAME_FROM = 1000;

    private final Player member = mock(Player.class);
    private final Player opponent = player();
    private final List<Long> shownAt = new ArrayList<>();
    private final List<ScreenLineShown> shown = new ArrayList<>();
    private MockedStatic<SpawnTable> spawnTables;
    private final ChangedSetting<UndergroundColiseumSettings> settings =
            ChangedSetting.of(GameSettings.UNDERGROUND_COLISEUM, "party-size=" + PARTY_SIZE);
    private UCArena arena;
    private long start;

    @BeforeEach
    void createArena() {
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        final ClientPort port = mock(ClientPort.class);
        when(member.getPort()).thenReturn(port);
        for (Player player : List.of(member, opponent)) {
            when(player.isOnline()).thenReturn(true);
            when(player.getX()).thenReturn(CAME_FROM);
        }
        doAnswer(invocation -> {
                    if (invocation.<Broadcast>getArgument(0).event() instanceof ScreenLineShown line) {
                        shownAt.add(WorldPartition.loop().gameNow() - start);
                        shown.add(line);
                    }
                    return null;
                })
                .when(port)
                .emitShared(any());

        final List<Player> leaders = List.of(member, opponent);
        arena = WorldLoopExtension.callInPass(() -> {
            final UCArena created = new UCArena(1, CURATOR, 1, 85);
            for (int i = 0; i < 2; i++) {
                final UCTeam team = new UCTeam(i, created, 0, 0, 0, TOWER);
                team.setParty(party(leaders.get(i)));
                created.setUCTeam(i, team);
            }
            for (int i = 0; i < 4; i++) {
                created.setUCPoint(i, new UCPoint(List.of(), new Location(0, 0, 0)));
            }
            return created;
        });
    }

    @AfterEach
    void restore() {
        WorldLoopExtension.runInPass(() -> arena.switchStatus(false));
        spawnTables.close();
        settings.close();
    }

    @Nested
    class PrepareStart {
        @Test
        void prepareStart_shouldCountDownOnLoopTimers_whenTheMatchIsAboutToBegin() {
            prepare();
            passAMinute();

            assertThat(shownAt)
                    .containsExactly(0L, 30_000L, 50_000L, 55_000L, 56_000L, 57_000L, 58_000L, 59_000L, 60_000L);
            assertThat(shown)
                    .containsExactly(
                            ScreenLineShown.of(
                                    NpcStringId.MATCH_BEGINS_IN_S1_MINUTE_S_PLEASE_GATHER_AROUND_THE_ADMINISTRATOR,
                                    Duration.ofSeconds(5),
                                    "1"),
                            remaining(5, "30"),
                            remaining(3, "10"),
                            remaining(1, "5"),
                            remaining(1, "4"),
                            remaining(1, "3"),
                            remaining(1, "2"),
                            remaining(1, "1"),
                            ScreenLineShown.of(
                                    NpcStringId
                                            .THE_MATCH_IS_AUTOMATICALLY_CANCELED_BECAUSE_YOU_ARE_TOO_FAR_FROM_THE_ADMISSION_MANAGER,
                                    Duration.ofSeconds(5)));
            assertThat(WorldLoopExtension.callInPass(arena::isBattleNow)).isFalse();
        }

        @Test
        void prepareStart_shouldStopTheCountdown_whenTheArenaStops(Loop world) {
            final long idleTimers = world.timers(TimeBase.GAME).size();
            prepare();
            WorldLoopExtension.passAfter(Duration.ofSeconds(30));

            WorldLoopExtension.runInPass(() -> arena.switchStatus(false));
            passAMinute();

            assertThat(shownAt).containsExactly(0L, 30_000L);
            assertThat(world.timers(TimeBase.GAME).size()).isEqualTo(idleTimers);
            assertThat(WorldLoopExtension.callInPass(arena::isBattleNow)).isFalse();
        }

        @Test
        void prepareStart_shouldGiveAwayAPlaceWithoutWins_whenTheMatchIsCalledOff() {
            final Player next = player();
            WorldLoopExtension.runInPass(() -> {
                arena.setReward(FAME);
                arena.getTeam(0).setStatus(UCTeam.WIN);
                arena.getTeam(0).stayForNextMatch();
            });

            prepare();
            passAMinute();
            WorldLoopExtension.runInPass(() -> {
                arena.getTeam(0).setParty(party(next));
                arena.getTeam(0).takeIn(next);
                arena.getTeam(0).setStatus(UCTeam.WIN);
            });

            assertThat(fameOf(next)).isEqualTo(FAME.amount());
        }

        @Test
        void prepareStart_shouldPutTheReadyTeamBackAtTheHeadOfTheList_whenTheOtherOneIsNotReady() {
            final long registered = 5;
            final Party ready =
                    WorldLoopExtension.callInPass(() -> arena.getTeam(1).getParty());
            when(ready.getMemberCount()).thenReturn(PARTY_SIZE);
            final Party later = party(player());
            WorldLoopExtension.runInPass(() -> {
                arena.getTeam(1).setRegisterTime(registered);
                arena.addWaiting(new UCWaiting(later, arena));
            });

            prepare();
            passAMinute();

            final List<UCWaiting> waiting = WorldLoopExtension.callInPass(arena::getWaitingList);
            assertThat(WorldLoopExtension.<List<Party>>callInPass(
                            () -> waiting.stream().map(UCWaiting::getParty).toList()))
                    .containsExactly(ready, later);
            assertThat(WorldLoopExtension.<Long>callInPass(
                            () -> waiting.getFirst().getRegisterMillis()))
                    .isEqualTo(registered);
            final InOrder states = inOrder(ready);
            states.verify(ready).setUCState(null);
            states.verify(ready).setUCState(waiting.getFirst());
        }
    }

    @Nested
    class SwitchStatus {
        @Test
        void switchStatus_shouldFreeBothPlacesWithoutAWinner_whenTheMatchHasNotBegun() {
            WorldLoopExtension.runInPass(() -> arena.setReward(FAME));
            prepare();

            WorldLoopExtension.runInPass(() -> arena.switchStatus(false));

            for (Player player : List.of(member, opponent)) {
                assertThat(fameOf(player)).isZero();
                verify(player, never()).teleToLocation(any(TeleportWhereType.class));
            }
            assertThat(WorldLoopExtension.callInPass(() ->
                            Stream.of(arena.getTeams()).map(UCTeam::getParty).toList()))
                    .containsOnlyNulls();
        }

        @Test
        void switchStatus_shouldNameTheTeamWithMoreKills_andBringBothBack_whenTheMatchIsFought() {
            try (MockedStatic<NpcData> npcs = mockStatic(NpcData.class)) {
                npcs.when(NpcData::getInstance).thenReturn(mock(NpcData.class));
                WorldLoopExtension.runInPass(() -> {
                    arena.setReward(FAME);
                    arena.splitMembersAndTeleport();
                    arena.startFight();
                    arena.getTeam(1).increaseKillCount();

                    arena.switchStatus(false);
                });
            }

            assertThat(fameOf(opponent)).isEqualTo(FAME.amount());
            assertThat(fameOf(member)).isZero();
            verify(member).teleToLocation(CAME_FROM, 0, 0, true);
            verify(opponent).teleToLocation(CAME_FROM, 0, 0, true);
        }

        @Test
        void switchStatus_shouldTakeEverybodyOffTheList_whenThePeriodEnds() {
            final List<Party> waiting = List.of(party(player()), party(player()));
            WorldLoopExtension.runInPass(() -> waiting.forEach(party -> arena.addWaiting(new UCWaiting(party, arena))));

            WorldLoopExtension.runInPass(() -> arena.switchStatus(false));

            assertThat(WorldLoopExtension.<Integer>callInPass(arena::getWaitingCount))
                    .isZero();
            waiting.forEach(party -> verify(party).setUCState(null));
        }
    }

    @Nested
    class RemoveTeams {
        @Test
        void removeTeams_shouldReturnTheMemberToTheSavedSpotAndForgetIt_whenItHasOne() {
            final Location left = WorldLoopExtension.callInPass(() -> {
                arena.splitMembersAndTeleport();
                arena.removeTeams();
                return ReturnPlace.take(member);
            });

            verify(member).teleToLocation(CAME_FROM, 0, 0, true);
            assertThat(left).isNull();
        }

        @Test
        void removeTeams_shouldSendTheMemberToTown_whenItHasNoSpotToReturnTo() {
            WorldLoopExtension.runInPass(() -> {
                arena.splitMembersAndTeleport();
                ReturnPlace.take(member);
                arena.removeTeams();
            });

            verify(member).teleToLocation(TeleportWhereType.TOWN);
        }

        @Test
        void removeTeams_shouldBringBackTheLastOne_whenItsPartyBrokeUp() {
            final boolean fighting = WorldLoopExtension.callInPass(() -> {
                arena.splitMembersAndTeleport();
                doNothing().when(arena.getTeam(0).getParty()).collectMembers(any());
                arena.removeTeams();
                return UndergroundColiseum.isFighting(member);
            });

            verify(member).teleToLocation(CAME_FROM, 0, 0, true);
            assertThat(fighting).isFalse();
        }

        @Test
        void removeTeams_shouldMoveNobody_whoHasLeftTheGameOrJoinedThePartySince() {
            final Player joined = player();
            WorldLoopExtension.runInPass(() -> {
                arena.splitMembersAndTeleport();
                arena.getTeam(0).onLeave(member);
                doAnswer(call -> call.<List<Player>>getArgument(0).add(joined))
                        .when(arena.getTeam(0).getParty())
                        .collectMembers(any());
                arena.removeTeams();
            });

            for (Player player : List.of(member, joined)) {
                verify(player, never()).teleToLocation(anyInt(), anyInt(), anyInt(), anyBoolean());
                verify(player, never()).teleToLocation(any(TeleportWhereType.class));
            }
        }
    }

    @Nested
    class GetWaitingList {
        @Test
        void getWaitingList_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> arena.getWaitingList().add(mock(UCWaiting.class))))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private static ScreenLineShown remaining(int shownFor, String seconds) {
        return ScreenLineShown.of(NpcStringId.S1_SECOND_S_REMAINING, Duration.ofSeconds(shownFor), seconds);
    }

    private static void passAMinute() {
        for (int second = 1; second <= 60; second++) {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
        }
    }

    private static int fameOf(Player player) {
        return WorldLoopExtension.callInPass(() -> Fame.of(player));
    }

    private void prepare() {
        WorldLoopExtension.runInPass(() -> {
            start = WorldPartition.loop().gameNow();
            arena.prepareStart();
        });
    }

    private static Party party(Player player) {
        final Party party = mock(Party.class);
        doAnswer(call -> {
                    final List<Player> target = call.getArgument(0);
                    target.add(player);
                    return null;
                })
                .when(party)
                .collectMembers(any());
        doCallRealMethod().when(party).tell(any(ViewEvent.class));
        return party;
    }

    private static Player player() {
        final Player player = mock(Player.class);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.isOnline()).thenReturn(true);
        return player;
    }
}
