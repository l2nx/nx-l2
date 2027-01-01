/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCBestTeam;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.repository.world.UndergroundColiseumBestTeamRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UndergroundColiseumManagerTest {
    private static final int ARENA = 1;

    private final UndergroundColiseumManager manager = new UndergroundColiseumManager(
            mock(UndergroundColiseumBestTeamRepository.class),
            mock(JdbcAggregateOperations.class),
            mock(ServerPeriods.class));
    private final Player first = leader(1, "First");
    private final Player second = leader(2, "Second");

    private static Player leader(int handle, String name) {
        final Player leader = mock(Player.class);
        when(leader.getObjectId()).thenReturn(handle);
        when(leader.getName()).thenReturn(name);
        return leader;
    }

    @Nested
    class UpdateBestTeam {
        @Test
        void updateBestTeam_shouldKeepTheFirstSeriesOfAnArena() {
            WorldLoopExtension.runInPass(() -> manager.updateBestTeam(ARENA, first, 2));

            assertBest("First", 2);
        }

        @ParameterizedTest(name = "{0} wins after 8")
        @CsvSource({"2, First, 8", "8, First, 8", "9, Second, 9"})
        void updateBestTeam_shouldKeepTheLongestSeries(int wins, String expectedLeader, int expectedWins) {
            WorldLoopExtension.runInPass(() -> {
                manager.updateBestTeam(ARENA, first, 8);
                manager.updateBestTeam(ARENA, second, wins);
            });

            assertBest(expectedLeader, expectedWins);
        }

        private void assertBest(String leader, int wins) {
            WorldLoopExtension.runInPass(() -> {
                final UCBestTeam actual = manager.getBestTeam(ARENA);
                assertThat(actual.getLeaderName()).isEqualTo(leader);
                assertThat(actual.getWins()).isEqualTo(wins);
            });
        }
    }
}
