/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00512_BladeUnderFoot.Q00512_BladeUnderFoot;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/**
 * What a kill gives with and without a party, to who is on the quest and to who is not. The record of the quests shows it
 * for the others; this one needs more than a step to come that far.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ChosenPartyMemberTest {
    private static final int RAID_OF_A_CASTLE = 25563;
    private static final int FRAGMENT = 9798;

    private final Player killer = mock(Player.class);
    private final Player member = mock(Player.class);
    private final Party party = mock(Party.class);
    private MockedStatic<Quest> statics;

    @BeforeEach
    void formAParty() {
        statics = mockStatic(
                Quest.class,
                call -> call.getMethod().getName().equals("checkDistanceToTarget")
                        ? call.callRealMethod()
                        : RETURNS_DEFAULTS.answer(call));
        when(party.getMemberCount()).thenReturn(2);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                .when(party)
                .collectMembers(any());
        when(party.forEachMember(any())).thenAnswer(call -> {
            final Function<Player, Boolean> action = call.getArgument(0);
            return action.apply(killer) && action.apply(member);
        });
        when(killer.getParty()).thenReturn(party);
        when(killer.isInParty()).thenReturn(true);
    }

    @AfterEach
    void closeStatics() {
        statics.close();
    }

    @ParameterizedTest(name = "in a party {0}, on the quest {1}")
    @CsvSource({"true, true", "true, false", "false, true", "false, false"})
    void onKill_shouldGiveTheFragments_onlyToWhoIsOnTheQuest(boolean inAParty, boolean onTheQuest) {
        final QuestState state = progressOfTheKiller();
        when(state.isStarted()).thenReturn(onTheQuest);
        if (!inAParty) {
            when(killer.getParty()).thenReturn(null);
            when(killer.isInParty()).thenReturn(false);
        }

        kill(mock(Q00512_BladeUnderFoot.class, CALLS_REAL_METHODS), RAID_OF_A_CASTLE);

        statics.verify(() -> Quest.collectItems(eq(killer), eq(FRAGMENT), anyLong()), times(onTheQuest ? 1 : 0));
    }

    private QuestState progressOfTheKiller() {
        final QuestState state = mock(QuestState.class);
        when(state.isCond(1)).thenReturn(true);
        when(state.isStarted()).thenReturn(true);
        when(state.getPlayer()).thenReturn(killer);
        when(killer.getQuestState(anyString())).thenReturn(state);
        return state;
    }

    private void kill(Quest quest, int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc, killer, false));
    }
}
