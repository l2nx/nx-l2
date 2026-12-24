/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.krateisCube;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.minigame.KrateiCube;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateiArenaTest {
    private MockedStatic<SpawnTable> spawnTables;

    @BeforeEach
    void stubSpawns() {
        spawnTables = mockStatic(SpawnTable.class);
        spawnTables.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));
    }

    @AfterEach
    void releaseSpawns() {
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
                return arena.isRegisterPlayer(player);
            });

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class RewardedPoints {
        @ParameterizedTest(name = "place {0} of 24")
        @CsvSource({"1, 98", "2, 74", "5, 59", "7, 56", "9, 55", "13, 53", "24, 52"})
        void rewardedPoints_shouldFollowThePlace(int place, int expected) {
            assertThat(KrateiArena.rewardedPoints(1_000, 0.05, 24, place)).isEqualTo(expected);
        }
    }

    @Nested
    class GetPlayers {
        @Test
        void getPlayers_shouldKeepTheRegistrationOrder() {
            final List<Player> expected = new ArrayList<>();
            for (int i = 0; i < 32; i++) {
                expected.add(mock(Player.class));
            }

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                final KrateiArena arena = new KrateiArena(1, 0, 70, 85, 2, 40);
                expected.forEach(arena::addRegisterPlayer);
                return List.copyOf(arena.getPlayers().keySet());
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void getPlayers_shouldReturnACopy_whenAPlayerLeavesAfterwards() {
            final Player player = mock(Player.class);

            final Map<Player, KrateiCubePlayer> actual = WorldLoopExtension.callInPass(() -> {
                final KrateiArena arena = new KrateiArena(1, 0, 70, 85, 2, 40);
                arena.addRegisterPlayer(player);
                final Map<Player, KrateiCubePlayer> players = arena.getPlayers();
                arena.removePlayer(player);
                return players;
            });

            assertThat(actual).containsOnlyKeys(player);
        }

        @Test
        void getPlayers_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() ->
                            new KrateiArena(1, 0, 70, 85, 2, 40).getPlayers().clear()))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
