/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.undergroundColiseum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.variables.PlayerVariables;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UCTeamTest {
    private final Player blue = fighter(1);
    private final Player red = fighter(2);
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
        when(player.getParty()).thenReturn(party);
        final PlayerVariables variables = mock(PlayerVariables.class);
        when(player.getVariables()).thenReturn(variables);
        return player;
    }

    private void startTheFight() {
        UndergroundColiseum.enterArena(blue);
        UndergroundColiseum.enterArena(red);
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
}
