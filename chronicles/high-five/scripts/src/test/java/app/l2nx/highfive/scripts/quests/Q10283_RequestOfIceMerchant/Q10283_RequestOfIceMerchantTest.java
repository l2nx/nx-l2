/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.QuestFields;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the quest with the script engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10283_RequestOfIceMerchantTest {
    private static final int KIER = 32022;
    private static final int JINIA = 32760;
    private static final String LOOK_AROUND = "32022-02.html";
    private static final String TOO_NOISY = "32022-03.html";
    private static final String FAREWELL = "32760-04.html";

    private final Q10283_RequestOfIceMerchant quest = mock(Q10283_RequestOfIceMerchant.class, CALLS_REAL_METHODS);
    private final Npc kier = npc(KIER);
    private final Player first = playerLookingForTheSword(268_400_001);
    private final Player second = playerLookingForTheSword(268_400_002);
    private final List<Npc> spawned = new ArrayList<>();
    private final List<Npc> leaving = new ArrayList<>();
    private MockedStatic<Quest> statics;

    @BeforeEach
    void stubTheWorld() {
        QuestFields.fill(quest, Q10283_RequestOfIceMerchant.class);
        doAnswer(call -> leaving.add(call.getArgument(2)))
                .when(quest)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doAnswer(call -> {
                    leaving.clear();
                    return null;
                })
                .when(quest)
                .cancelQuestTimers(anyString());
        statics = mockStatic(Quest.class);
        statics.when(() -> Quest.addSpawn(
                        anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyLong(), anyBoolean()))
                .thenAnswer(call -> {
                    final Npc jinia = npc(call.getArgument(0));
                    spawned.add(jinia);
                    return jinia;
                });
    }

    @AfterEach
    void closeStatics() {
        statics.close();
    }

    @Test
    void onEvent_shouldBringJiniaToTheNextPlayer_whenTheFirstNeverTalkedToHer() {
        final String whileSheIsThere = WorldLoopExtension.callInPass(() -> {
            quest.onEvent(LOOK_AROUND, kier, first);
            return quest.onEvent(LOOK_AROUND, kier, second);
        });
        runOutOfTime();
        WorldLoopExtension.runInPass(() -> quest.onEvent(LOOK_AROUND, kier, second));

        assertThat(whileSheIsThere).isEqualTo(TOO_NOISY);
        assertThat(spawned).hasSize(2);
        verify(spawned.getFirst()).deleteMe();
    }

    @Test
    void onEvent_shouldLeaveOneDepartureOfJinia_whenThePlayerFinishesWithHer() {
        WorldLoopExtension.runInPass(() -> {
            quest.onEvent(LOOK_AROUND, kier, first);
            quest.onEvent(FAREWELL, spawned.getFirst(), first);
        });

        assertThat(leaving).containsExactly(spawned.getFirst());
    }

    private void runOutOfTime() {
        final List<Npc> due = List.copyOf(leaving);
        leaving.clear();
        WorldLoopExtension.runInPass(() -> due.forEach(npc -> quest.onEvent("DESPAWN", npc, null)));
    }

    private static Player playerLookingForTheSword(int objectId) {
        final QuestState state = mock(QuestState.class);
        when(state.isMemoState(2)).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getQuestState(any())).thenReturn(state);
        return player;
    }

    private static Npc npc(int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.deleteMe()).thenAnswer(_ -> {
            when(npc.isDecayed()).thenReturn(true);
            return true;
        });
        return npc;
    }
}
