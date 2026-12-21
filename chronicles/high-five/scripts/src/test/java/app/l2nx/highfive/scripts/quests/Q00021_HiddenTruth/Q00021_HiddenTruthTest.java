/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00021_HiddenTruth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.lang.reflect.Field;
import java.util.ArrayList;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

// The constructor registers the quest with the script engine; the mock runs the real handlers on the page list
// installed here, with spawns, timers and walks stubbed.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00021_HiddenTruthTest {
    private static final int GHOST_OF_VON_HELLMAN = 31524;
    private static final int GHOST_OF_VON_HELLMANS_PAGE = 31525;
    private static final int MAX_PAGES = 5;
    private static final String NO_QUEST_MSG = "no-quest";

    private final Q00021_HiddenTruth quest = mock(Q00021_HiddenTruth.class, CALLS_REAL_METHODS);
    private final Npc ghost = npc(GHOST_OF_VON_HELLMAN);
    private final List<Npc> spawned = new ArrayList<>();
    private MockedStatic<Quest> statics;
    private MockedStatic<WalkingManager> walking;
    private int nextPlayerId = 268_400_000;

    @BeforeEach
    void stubTheWorld() throws ReflectiveOperationException {
        final Field pages = Q00021_HiddenTruth.class.getDeclaredField("pages");
        pages.setAccessible(true);
        pages.set(quest, new ArrayList<Npc>());
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());
        statics = mockStatic(Quest.class);
        statics.when(() -> Quest.addSpawn(anyInt(), any(IPositionable.class), anyBoolean(), anyLong()))
                .thenAnswer(invocation -> {
                    final Npc page = npc(GHOST_OF_VON_HELLMANS_PAGE);
                    spawned.add(page);
                    return page;
                });
        statics.when(() -> Quest.getNoQuestMsg(any())).thenReturn(NO_QUEST_MSG);
        walking = mockStatic(WalkingManager.class);
        walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
    }

    @AfterEach
    void closeStatics() {
        walking.close();
        statics.close();
    }

    @Nested
    class Despawn {
        @Test
        void despawn_shouldDeleteThePageAndFreeItsPlace_whenTheTimerCarriesNoPlayer() {
            final List<Player> players = new ArrayList<>();
            for (int i = 0; i <= MAX_PAGES; i++) {
                players.add(playerAtCondition3());
            }

            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                for (int i = 0; i < MAX_PAGES; i++) {
                    quest.onEvent("31524-06.html", ghost, players.get(i));
                }
                final String full = quest.onEvent("31524-06.html", ghost, players.get(MAX_PAGES));
                quest.notifyEvent("DESPAWN", spawned.getFirst(), null);
                return List.of(full, quest.onEvent("31524-06.html", ghost, players.get(MAX_PAGES)));
            });

            assertThat(actual).containsExactly("31524-06a.html", "31524-06.html");
            verify(spawned.getFirst()).deleteMe();
        }
    }

    @Nested
    class PagePerPlayer {
        @Test
        void onTalk_shouldSpawnAPageForEachPlayer_whenAnotherPlayerAlreadyHasOne() {
            final Player first = playerAtCondition3();
            final Player second = playerAtCondition3();

            final List<String> actual = WorldLoopExtension.callInPass(
                    () -> List.of(quest.onTalk(ghost, first), quest.onTalk(ghost, second), quest.onTalk(ghost, first)));

            assertThat(actual).containsExactly("31524-07.html", "31524-07.html", "31524-07b.html");
        }

        @Test
        void onTalk_shouldTellOnlyThePageThatReachedItsRouteEnd_thatItArrived() {
            final Player first = playerAtCondition3();
            final Player second = playerAtCondition3();

            final List<String> actual = WorldLoopExtension.callInPass(() -> {
                quest.onTalk(ghost, first);
                quest.onTalk(ghost, second);
                quest.onRouteFinished(spawned.get(0));
                return List.of(quest.onTalk(spawned.get(1), second), quest.onTalk(spawned.get(0), first));
            });

            assertThat(actual).containsExactly("31525-01.html", "31525-02.html");
        }

        @ParameterizedTest(name = "route ended: {0}")
        @ValueSource(booleans = {false, true})
        void onTalk_shouldGiveTheNoQuestAnswerAndKeepThePage_whenThePageIsAnotherPlayers(boolean routeEnded) {
            final Player owner = playerAtCondition3();
            final Player stranger = playerAtCondition3();

            final String actual = WorldLoopExtension.callInPass(() -> {
                quest.onTalk(ghost, owner);
                if (routeEnded) {
                    quest.onRouteFinished(spawned.getFirst());
                }
                return quest.onTalk(spawned.getFirst(), stranger);
            });

            assertThat(actual).isEqualTo(NO_QUEST_MSG);
            verify(quest, never()).startQuestTimer(eq("DESPAWN"), anyLong(), any(), eq(stranger));
        }
    }

    private Player playerAtCondition3() {
        final QuestState state = mock(QuestState.class);
        when(state.isCond(3)).thenReturn(true);
        when(state.getCond()).thenReturn(3);
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(nextPlayerId++);
        when(player.getQuestState(any())).thenReturn(state);
        return player;
    }

    // The page keeps its owner in the script value and its route end in its variables, as a live npc does.
    private static Npc npc(int id) {
        final Npc npc = mock(Npc.class);
        final int[] scriptValue = new int[1];
        final NpcVariables variables = new NpcVariables();
        when(npc.getId()).thenReturn(id);
        doAnswer(invocation -> {
                    scriptValue[0] = invocation.getArgument(0);
                    return null;
                })
                .when(npc)
                .setScriptValue(anyInt());
        when(npc.getScriptValue()).thenAnswer(invocation -> scriptValue[0]);
        when(npc.getVariables()).thenReturn(variables);
        return npc;
    }
}
