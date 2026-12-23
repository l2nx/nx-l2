/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00142_FallenAngelRequestOfDawn;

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

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.QuestFields;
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
class Q00142_FallenAngelRequestOfDawnTest {
    private static final int FALLEN_ANGEL = 27338;
    private static final int NOBLE_ANT_LEADER = 20090;
    private static final int PROPHECY_FRAGMENT = 10352;
    private static final long ALL_FRAGMENTS = 30;
    private static final String CALL_THE_ANGEL = "32368-04.html";
    private static final String ANGEL_IS_THERE = "32368-03.html";

    private final Q00142_FallenAngelRequestOfDawn quest =
            mock(Q00142_FallenAngelRequestOfDawn.class, CALLS_REAL_METHODS);
    private final Player killer = mock(Player.class);
    private final Player member = mock(Player.class);
    private final QuestState progress = mock(QuestState.class);
    private MockedStatic<Quest> statics;

    @BeforeEach
    void putTheMemberAtTheFragments() {
        QuestFields.fill(quest, Q00142_FallenAngelRequestOfDawn.class);
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());
        statics = mockStatic(Quest.class);
        when(progress.isSet("cond")).thenReturn(true);
        when(progress.get("cond")).thenReturn("4");
        when(member.getQuestState(anyString())).thenReturn(progress);
        when(member.isInsideRadius3D(any(WorldObject.class), anyInt())).thenReturn(true);

        final Party party = mock(Party.class);
        when(party.getMemberCount()).thenReturn(2);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
    }

    @AfterEach
    void closeStatics() {
        statics.close();
    }

    @Test
    void onKill_shouldLetTheAngelBeCalledAgain_whenAPlayerWithoutTheQuestKilledIt() {
        final Npc stone = mock(Npc.class);
        final Npc angel = npc(FALLEN_ANGEL);
        statics.when(() -> Quest.addSpawn(
                        eq(FALLEN_ANGEL), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyLong()))
                .thenReturn(angel);

        final List<String> actual = WorldLoopExtension.callInPass(() -> {
            quest.onEvent(CALL_THE_ANGEL, stone, member);
            final String second = quest.onEvent(CALL_THE_ANGEL, stone, member);
            when(angel.isDead()).thenReturn(true);
            quest.onKill(angel, killer, false);
            return List.of(second, quest.onEvent(CALL_THE_ANGEL, stone, member));
        });

        assertThat(actual).containsExactly(ANGEL_IS_THERE, CALL_THE_ANGEL);
        verify(progress, never()).setCond(6, true);
    }

    @Test
    void onKill_shouldGiveTheFragmentToTheMemberWhoLooksForIt() {
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(NOBLE_ANT_LEADER), killer, false));

        statics.verify(() -> Quest.giveItems(member, PROPHECY_FRAGMENT, 1));
        statics.verify(() -> Quest.giveItems(eq(killer), anyInt(), anyLong()), never());
    }

    @Test
    void onKill_shouldTakeAllFragmentsFromThatMember_withTheLastOne() {
        statics.when(() -> Quest.getQuestItemsCount(member, PROPHECY_FRAGMENT)).thenReturn(ALL_FRAGMENTS);

        WorldLoopExtension.runInPass(() -> quest.onKill(npc(NOBLE_ANT_LEADER), killer, false));

        statics.verify(() -> Quest.takeItems(member, PROPHECY_FRAGMENT, -1));
        verify(progress).setCond(5, true);
    }

    private static Npc npc(int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        return npc;
    }
}
