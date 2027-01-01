/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.holders.player.ArenaParticipantsHolder;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.PrivateStores;
import java.util.List;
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
class BlockCheckerManagerTest {
    private static final int ARENA = 0;
    private static final int COIN = 13067;
    private static final int RED = 0;
    private static final int BLUE = 1;

    private final HeldItems items = new HeldItems();
    private final Player scorer = items.player(80, 20, 1_000);
    private final Player idler = items.player(80, 20, 1_000);
    private final Player blue = items.player(80, 20, 1_000);
    private final ArenaParticipantsHolder holder = mock(ArenaParticipantsHolder.class);

    @BeforeEach
    void coins() {
        items.template(COIN, "is_stackable", true);
    }

    @AfterEach
    void releaseTheItems() {
        items.close();
    }

    private static long coinsOf(Player player) {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(COIN, -1));
    }

    @Nested
    class StartEvent {
        @ParameterizedTest(name = "red {0}, blue {1}")
        @CsvSource({"0, 2", "2, 0"})
        void run_shouldBeginNothing_andFreeTheArena_whenATeamIsEmpty(int red, int blue) {
            when(holder.getRedTeamSize()).thenReturn(red);
            when(holder.getBlueTeamSize()).thenReturn(blue);
            final HandysBlockCheckerManager arenas = mock(HandysBlockCheckerManager.class);
            final BlockCheckerManager event =
                    WorldLoopExtension.callInPass(() -> new BlockCheckerManager(holder, ARENA));

            try (MockedStatic<HandysBlockCheckerManager> bridge = mockStatic(HandysBlockCheckerManager.class);
                    MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
                bridge.when(HandysBlockCheckerManager::getInstance).thenReturn(arenas);
                skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
                WorldLoopExtension.runInPass(() -> event.new StartEvent().run());
            }

            verify(arenas).setArenaFree(ARENA);
            assertThat(WorldLoopExtension.callInPass(event::isStarted)).isFalse();
        }

        @Test
        void run_shouldCloseTheStore_whichAPlayerOpenedWhileWaiting() {
            when(holder.getRedTeamSize()).thenReturn(1);
            when(holder.getBlueTeamSize()).thenReturn(1);
            when(holder.getRedPlayers()).thenReturn(List.of(scorer));
            when(holder.getAllPlayers()).thenReturn(List.of(scorer));
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));

            final boolean open = WorldLoopExtension.callInPass(() -> {
                try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                    data.when(SkillData::getInstance).thenReturn(skills);
                    PrivateStores.open(scorer, PrivateStoreType.SELL);
                    final BlockCheckerManager event = new BlockCheckerManager(holder, ARENA);
                    event.new StartEvent().run();
                    // The blocks of the first round are not the subject here.
                    event.started = false;
                }
                return PrivateStores.isOpen(scorer);
            });

            assertThat(open).isFalse();
        }
    }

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

            assertThat(coinsOf(scorer)).as("as a winner and as the first").isEqualTo(2 + 8);
            assertThat(coinsOf(idler)).isZero();
            assertThat(coinsOf(blue)).isZero();
        }

        @Test
        void run_shouldRewardOnlyTheLosersOfTheEnd_whenAPlayerJoinsTheLosingTeamDuringTheReward() {
            final Player blueIdler = items.player(80, 20, 1_000);
            final Player newcomer = items.player(80, 20, 1_000);
            final PlayerInventory blueBag = spy(blue.getInventory());
            when(blue.getInventory()).thenReturn(blueBag);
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
                    doAnswer(call -> {
                                for (int i = 0; i < 10; i++) {
                                    event.increasePlayerPoints(newcomer, BLUE);
                                }
                                return call.callRealMethod();
                            })
                            .when(blueBag)
                            .addItem(ItemProcessType.QUEST, COIN, 2, blue, blue);
                    event.new EndEvent().run();
                });
            }

            assertThat(coinsOf(blue)).isEqualTo(2);
            assertThat(coinsOf(newcomer)).isZero();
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
