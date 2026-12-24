/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.model.QuestStates;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestStateTest {
    @Test
    void exitQuest_shouldLeaveNoStep_whenTheQuestStaysCompleted() {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn("Q00999_Finished");
        final Player player = mock(Player.class);

        final boolean stillOnTheStep = WorldLoopExtension.callInPass(() -> {
            QuestStates.KEY.attach(player, new QuestStates(List.of()));
            final QuestState state = spy(new QuestState(quest, player, State.STARTED));
            doReturn(quest).when(state).getQuest();
            state.setInternal("cond", "3");
            state.exitQuest(false);
            return state.isCond(3);
        });

        assertThat(stillOnTheStep).isFalse();
    }

    @Test
    void remembers_shouldBeTheFirstAskedAbout_untilTheVariableIsGone() {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn("Q00999_Remembers");
        final UUID first = new UUID(0, 1);
        final UUID second = new UUID(0, 2);

        final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
            final Player player = mock(Player.class);
            QuestStates.KEY.attach(player, new QuestStates(List.of()));
            final QuestState state = new QuestState(quest, player, State.STARTED);
            final List<Boolean> answers = new ArrayList<>();
            answers.add(state.remembers("confidantId", first));
            answers.add(state.remembers("confidantId", second));
            answers.add(state.remembers("confidantId", first));
            state.unset("confidantId");
            answers.add(state.remembers("confidantId", second));
            return answers;
        });

        assertThat(actual).containsExactly(true, false, true, true);
    }
}
