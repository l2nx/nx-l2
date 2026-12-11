/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlockCheckerManagerTest {
    private static final int ARENA = 0;
    private static final int COIN = 13067;
    private static final int RED = 0;
    private static final int BLUE = 1;

    private final Player scorer = mock(Player.class);
    private final Player idler = mock(Player.class);
    private final Player blue = mock(Player.class);
    private final ArenaParticipantsHolder holder = mock(ArenaParticipantsHolder.class);

    @Nested
    class EndEvent {
        @Test
        void run_shouldRewardOnlyWinnersWithTenPoints_whenTheTeamHasALowScorer() {
            when(holder.getRedPlayers()).thenReturn(List.of(scorer, idler));
            when(holder.getBluePlayers()).thenReturn(List.of(blue));
            when(holder.getAllPlayers()).thenReturn(List.of());

            try (MockedStatic<HandysBlockCheckerManager> bridge = mockStatic(HandysBlockCheckerManager.class)) {
                bridge.when(HandysBlockCheckerManager::getInstance).thenReturn(mock(HandysBlockCheckerManager.class));

                WorldLoopExtension.runInPass(() -> {
                    final BlockCheckerManager event = new BlockCheckerManager(holder, ARENA);
                    for (int i = 0; i < 12; i++) {
                        event.increasePlayerPoints(scorer, RED);
                    }
                    for (int i = 0; i < 5; i++) {
                        event.increasePlayerPoints(idler, RED);
                    }
                    event.new EndEvent().run();
                });
            }

            verify(scorer).addItem(ItemProcessType.QUEST, COIN, 2, scorer, true);
            verify(scorer).addItem(ItemProcessType.QUEST, COIN, 8, scorer, true);
            verify(idler, never()).addItem(any(ItemProcessType.class), anyInt(), anyLong(), any(), anyBoolean());
            verify(blue, never()).addItem(any(ItemProcessType.class), eq(COIN), anyLong(), any(), anyBoolean());
        }

        @Test
        void run_shouldRewardOnlyTheLosersOfTheEnd_whenAPlayerJoinsTheLosingTeamDuringTheReward() {
            final Player blueIdler = mock(Player.class);
            final Player newcomer = mock(Player.class);
            when(holder.getRedPlayers()).thenReturn(List.of(scorer));
            when(holder.getBluePlayers()).thenReturn(List.of(blue, blueIdler));
            when(holder.getAllPlayers()).thenReturn(List.of());

            try (MockedStatic<HandysBlockCheckerManager> bridge = mockStatic(HandysBlockCheckerManager.class)) {
                bridge.when(HandysBlockCheckerManager::getInstance).thenReturn(mock(HandysBlockCheckerManager.class));

                WorldLoopExtension.runInPass(() -> {
                    final BlockCheckerManager event = new BlockCheckerManager(holder, ARENA);
                    for (int i = 0; i < 10; i++) {
                        event.increasePlayerPoints(blue, BLUE);
                    }
                    for (int i = 0; i < 21; i++) {
                        event.increasePlayerPoints(scorer, RED);
                    }
                    when(blue.addItem(ItemProcessType.QUEST, COIN, 2, blue, true))
                            .thenAnswer(_ -> {
                                for (int i = 0; i < 10; i++) {
                                    event.increasePlayerPoints(newcomer, BLUE);
                                }
                                return null;
                            });
                    event.new EndEvent().run();
                });
            }

            verify(blue).addItem(ItemProcessType.QUEST, COIN, 2, blue, true);
            verify(newcomer, never()).addItem(any(ItemProcessType.class), anyInt(), anyLong(), any(), anyBoolean());
        }
    }

    @Nested
    class GetPlayerPoints {
        @Test
        void getPlayerPoints_shouldReturnZero_whenThePlayerIsOfTheOtherTeam() {
            when(holder.getRedPlayers()).thenReturn(List.of(scorer));
            when(holder.getBluePlayers()).thenReturn(List.of(blue));

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final BlockCheckerManager event = new BlockCheckerManager(holder, ARENA);
                for (int i = 0; i < 3; i++) {
                    event.increasePlayerPoints(blue, BLUE);
                }
                return List.of(event.getPlayerPoints(blue, true), event.getPlayerPoints(blue, false));
            });

            assertThat(actual).containsExactly(0, 3);
        }
    }
}
