/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.undergroundColiseum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.UCTower;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.UNDERGROUND_COLISEUM")
class UCTeamTest {
    private static final int PARTY_SIZE = 7;

    private final Player blue = fighter(1);
    private final Player red = fighter(2);
    private final ChangedSetting<UndergroundColiseumSettings> settings =
            ChangedSetting.of(GameSettings.UNDERGROUND_COLISEUM, "party-size=" + PARTY_SIZE);
    private MockedStatic<SpawnTable> spawnTables;
    private UCArena arena;
    private UCTeam blueTeam;
    private UCTeam redTeam;

    @BeforeEach
    void createArena() {
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
        WorldLoopExtension.runInPass(() -> {
            arena = new UCArena(1, 32_377, 1, 85);
            blueTeam = team(0, blue);
            redTeam = team(1, red);
            for (int i = 0; i < 4; i++) {
                arena.setUCPoint(i, new UCPoint(List.of(), new Location(0, 0, 0)));
            }
        });
    }

    @AfterEach
    void close() {
        WorldLoopExtension.runInPass(() -> arena.switchStatus(false));
        spawnTables.close();
        settings.close();
    }

    private UCTeam team(int index, Player member) {
        final UCTeam team = new UCTeam(index, arena, 0, 0, 0, 32_378);
        final Party party = member.getParty();
        team.setParty(party);
        arena.setUCTeam(index, team);
        return team;
    }

    private static Player fighter(int handle) {
        final Player player = WorldTestObjects.player(handle);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).add(player))
                .when(party)
                .collectMembers(any());
        when(party.getLeader()).thenReturn(player);
        when(party.getMemberCount()).thenReturn(PARTY_SIZE);
        when(player.getParty()).thenReturn(party);
        return player;
    }

    private void startTheFight() {
        blueTeam.takeIn(blue);
        redTeam.takeIn(red);
    }

    /** Within the pass, before the end of the match runs. */
    private List<Byte> decided() {
        return List.of(blueTeam.getStatus(), redTeam.getStatus());
    }

    @Test
    void onKill_shouldNameOneWinner_whenTheLastOfBothTeamsDieAtOnce() {
        when(blue.isDead()).thenReturn(true);
        when(red.isDead()).thenReturn(true);

        final List<Byte> decided = WorldLoopExtension.callInPass(() -> {
            startTheFight();
            blueTeam.onKill(blue, red);
            redTeam.onKill(red, blue);
            return decided();
        });

        assertThat(decided).containsExactly(UCTeam.FAIL, UCTeam.WIN);
    }

    @Test
    void onKill_shouldDecideNothing_beforeTheMatchHasBegun() {
        when(blue.isDead()).thenReturn(true);

        final List<Byte> decided = WorldLoopExtension.callInPass(() -> {
            blueTeam.onKill(blue, red);
            return decided();
        });

        assertThat(decided).containsOnly(UCTeam.NOT_DECIDED);
        // When the time is up, the kills decide.
        assertThat(WorldLoopExtension.<Integer>callInPass(redTeam::getKillCount))
                .isZero();
    }

    @Test
    void winner_shouldMeetTheNextTeamInAnOpenMatch() {
        final Player next = fighter(3);

        final List<Object> actual = WorldLoopExtension.callInPass(() -> {
            startTheFight();
            redTeam.increaseKillCount();
            arena.addWaiting(new UCWaiting(next.getParty(), arena));

            new UCRunningTask(arena).run();

            return List.of(redTeam.getParty(), blueTeam.getParty(), redTeam.getStatus(), redTeam.getKillCount());
        });

        assertThat(actual).containsExactly(red.getParty(), next.getParty(), UCTeam.NOT_DECIDED, 0);
    }

    @Test
    void winner_shouldLeaveTheNextTeamOnTheList_whenItsPartyIsTooSmallToStay() {
        final Player next = fighter(3);

        final List<Party> waiting = WorldLoopExtension.callInPass(() -> {
            startTheFight();
            redTeam.increaseKillCount();
            arena.addWaiting(new UCWaiting(next.getParty(), arena));
            when(red.getParty().getMemberCount()).thenReturn(PARTY_SIZE - 1);

            new UCRunningTask(arena).run();

            assertThat(redTeam.getParty()).isNull();
            assertThat(arena.isBattleNow()).isFalse();
            return arena.getWaitingList().stream().map(UCWaiting::getParty).toList();
        });

        assertThat(waiting).containsExactly(next.getParty());
    }

    @Nested
    class OnLeave {
        @Test
        void onLeave_shouldEndTheMatch_whenNobodyElseOfTheTeamStands() {
            final Player fallen = fighter(3);
            when(fallen.isDead()).thenReturn(true);

            final List<Byte> decided = WorldLoopExtension.callInPass(() -> {
                startTheFight();
                blueTeam.takeIn(fallen);
                blueTeam.onLeave(blue);
                return decided();
            });

            assertThat(decided).containsExactly(UCTeam.FAIL, UCTeam.WIN);
        }

        @Test
        void onLeave_shouldLeaveTheMatchOpen_whenSomebodyElseStands() {
            final Player standing = fighter(3);

            final List<Byte> decided = WorldLoopExtension.callInPass(() -> {
                startTheFight();
                blueTeam.takeIn(standing);
                blueTeam.onLeave(blue);
                return decided();
            });

            assertThat(decided).containsOnly(UCTeam.NOT_DECIDED);
        }
    }

    @Nested
    class DeleteTower {
        private final MockedConstruction<UCTower> towers =
                mockConstruction(UCTower.class, (tower, built) -> StandIns.withVitals(tower));
        private final MockedStatic<NpcData> npcs = mockStatic(NpcData.class);

        @BeforeEach
        void nameTheTower() {
            final NpcData data = mock(NpcData.class);
            when(data.getTemplate(anyInt())).thenReturn(mock(NpcTemplate.class));
            npcs.when(NpcData::getInstance).thenReturn(data);
        }

        @AfterEach
        void release() {
            npcs.close();
            towers.close();
        }

        private void startWithTowers() {
            startTheFight();
            blueTeam.spawnTower();
            redTeam.spawnTower();
        }

        @Test
        void deleteTower_shouldEndTheMatch_whenNobodyOfTheTeamStands() {
            when(blue.isDead()).thenReturn(true);

            final List<Byte> decided = WorldLoopExtension.callInPass(() -> {
                startWithTowers();
                blueTeam.onKill(blue, red);
                blueTeam.deleteTower();
                return decided();
            });

            assertThat(decided).containsExactly(UCTeam.FAIL, UCTeam.WIN);
        }

        @Test
        void deleteTower_shouldLeaveTheMatchOpenUntilTheLastDeath_whenSomebodyStands() {
            final List<Byte> afterTheFall = WorldLoopExtension.callInPass(() -> {
                startWithTowers();
                blueTeam.deleteTower();
                return decided();
            });
            when(blue.isDead()).thenReturn(true);

            final List<Byte> afterTheDeath = WorldLoopExtension.callInPass(() -> {
                blueTeam.onKill(blue, red);
                return decided();
            });

            assertThat(afterTheFall).containsOnly(UCTeam.NOT_DECIDED);
            assertThat(afterTheDeath).containsExactly(UCTeam.FAIL, UCTeam.WIN);
        }

        @Test
        void deleteTower_shouldLeaveTheMatchOpen_whenTheLastOfABrokenPartyStands() {
            final List<Byte> afterTheFall = WorldLoopExtension.callInPass(() -> {
                startWithTowers();
                doNothing().when(blueTeam.getParty()).collectMembers(any());
                blueTeam.deleteTower();
                return decided();
            });

            assertThat(afterTheFall).containsOnly(UCTeam.NOT_DECIDED);
        }

        @Test
        void deleteTower_shouldEndTheMatch_whenWhoStoodHasLeftTheGame() {
            final List<Byte> afterTheLeave = WorldLoopExtension.callInPass(() -> {
                startWithTowers();
                blueTeam.onLeave(blue);
                return decided();
            });
            final List<Byte> afterTheFall = WorldLoopExtension.callInPass(() -> {
                blueTeam.deleteTower();
                return decided();
            });

            assertThat(afterTheLeave).containsOnly(UCTeam.NOT_DECIDED);
            assertThat(afterTheFall).containsExactly(UCTeam.FAIL, UCTeam.WIN);
        }

        @Test
        void deleteTower_shouldLeaveTheResultToTheKills_whenTheTimeIsUp() {
            when(red.isDead()).thenReturn(true);

            final List<Byte> decided = WorldLoopExtension.callInPass(() -> {
                startWithTowers();
                redTeam.onKill(red, blue);
                arena.generateWinner();
                return decided();
            });

            assertThat(decided).containsExactly(UCTeam.WIN, UCTeam.FAIL);
        }
    }
}
