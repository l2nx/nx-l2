/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCArena;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCTeam;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MinigameViewsTest {
    private static Player player(String name) {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        return player;
    }

    private static UCTeam team(int kills, Player... members) {
        final UCTeam team = mock(UCTeam.class);
        when(team.getKillCount()).thenReturn(kills);
        if (members.length > 0) {
            final Party party = mock(Party.class);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                    .when(party)
                    .collectMembers(any());
            when(team.getParty()).thenReturn(party);
        }
        return team;
    }

    /** The table of the client has 25 lines. */
    @Test
    void scores_shouldShowTheFirst25_inTheirOrder() {
        final Map<Player, Integer> scores = new LinkedHashMap<>();
        for (int i = 0; i < 26; i++) {
            scores.put(player("P" + i), 100 - i);
        }

        final MatchScoresShown shown = MatchScoresShown.of(MatchPhase.OVER, scores);

        assertThat(shown.phase()).isEqualTo(MatchPhase.OVER);
        assertThat(shown.scores())
                .hasSize(25)
                .startsWith(new MatchScoresShown.Score("P0", 100))
                .endsWith(new MatchScoresShown.Score("P24", 76));
    }

    @Test
    void record_shouldNameEachFighter_andNoneOfATeamWithoutAParty() {
        final Player fighter = player("Al");
        final UCTeam blue = team(4, fighter);
        final UCTeam red = team(1);
        final UCArena arena = mock(UCArena.class);
        when(arena.getTeam(0)).thenReturn(blue);
        when(arena.getTeam(1)).thenReturn(red);

        try (MockedStatic<UndergroundColiseum> coliseum = mockStatic(UndergroundColiseum.class)) {
            coliseum.when(() -> UndergroundColiseum.killsOf(fighter)).thenReturn(4);
            coliseum.when(() -> UndergroundColiseum.deathsOf(fighter)).thenReturn(1);

            assertThat(WorldLoopExtension.callInPass(() -> ColiseumRecordShown.of(MatchPhase.OVER, 1, arena)))
                    .isEqualTo(new ColiseumRecordShown(
                            MatchPhase.OVER,
                            1,
                            new ColiseumRecordShown.Side(4, List.of(new ColiseumRecordShown.Fighter("Al", 4, 1))),
                            new ColiseumRecordShown.Side(1, List.of())));
        }
        assertThat(ColiseumKillsShown.of(arena)).isEqualTo(new ColiseumKillsShown(4, 1));
    }
}
