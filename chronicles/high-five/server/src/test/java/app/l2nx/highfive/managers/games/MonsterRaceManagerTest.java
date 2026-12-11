/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.managers.games.MonsterRaceManager.HistoryInfo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.minigame.MonsterRaceRepository;
import app.l2nx.highfive.repository.minigame.model.MonsterRaceResult;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MonsterRaceManagerTest {
    private final MonsterRaceRepository races = mock(MonsterRaceRepository.class);
    private final MonsterRaceManager manager = new MonsterRaceManager(races);

    @Nested
    class LoadBets {
        @Test
        void loadBets_shouldGiveEveryLaneAnOdd_whenOnlySomeLanesHaveStoredBets() {
            when(races.findBets()).thenReturn(Map.of(3, 1_000L));

            final List<Double> actual = WorldLoopExtension.callInPass(() -> {
                manager.loadBets();
                manager.calculateOdds();
                return manager.getOdds();
            });

            assertThat(actual).containsExactly(0D, 0D, 1.25, 0D, 0D, 0D, 0D, 0D);
        }
    }

    @Nested
    class GetOdds {
        @Test
        void getOdds_shouldReturnACopy_whenOddsAreRecalculatedAfterwards() {
            when(races.findBets()).thenReturn(Map.of(3, 1_000L));

            final List<Double> actual = WorldLoopExtension.callInPass(() -> {
                manager.loadBets();
                manager.calculateOdds();
                final List<Double> odds = manager.getOdds();
                manager.setBetOnLane(1, 1_000L, false);
                manager.calculateOdds();
                return odds;
            });

            assertThat(actual).containsExactly(0D, 0D, 1.25, 0D, 0D, 0D, 0D, 0D);
        }
    }

    @Nested
    class GetHistoryInfo {
        @ParameterizedTest(name = "race {0} -> {1}")
        @CsvSource({"1, 1", "3, 3", "0, ", "4, "})
        void getHistoryInfo_shouldFindTheRace_whenItWasRun(int raceId, Integer expected) {
            final HistoryInfo actual = WorldLoopExtension.callInPass(() -> {
                loadRaces(3);
                return manager.getHistoryInfo(raceId);
            });

            assertThat(actual == null ? null : actual.getRaceId()).isEqualTo(expected);
        }
    }

    @Nested
    class GetRecentHistory {
        @Test
        void getRecentHistory_shouldReturnTheLastRacesNewestFirst() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                loadRaces(9);
                return manager.getRecentHistory(7).stream()
                        .map(HistoryInfo::getRaceId)
                        .toList();
            });

            assertThat(actual).containsExactly(9, 8, 7, 6, 5, 4, 3);
        }
    }

    private void loadRaces(int count) {
        when(races.findResults())
                .thenReturn(IntStream.rangeClosed(1, count)
                        .mapToObj(id -> new MonsterRaceResult(id, 0, 1, 1.5))
                        .toList());
        manager.loadHistory();
    }
}
