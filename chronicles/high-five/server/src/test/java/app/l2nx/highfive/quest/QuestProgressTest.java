/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.message.view.SoundPlayed;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestProgressTest {
    private static final QuestSubject FLUTE = QuestSubject.named("flute");

    @Test
    void quest_shouldBeAboutTheLastOneItRemembers_andNobodyBefore() {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn("Q00999_Remembers");
        final Player player = mock(Player.class);
        final UUID first = new UUID(0, 1);
        final UUID second = new UUID(0, 2);

        final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
            QuestStates.KEY.attach(player, new QuestStates(List.of()));
            final QuestProgress progress = new QuestProgress(quest, player, false);
            final List<Boolean> answers = new ArrayList<>();
            answers.add(progress.knows(FLUTE));
            answers.add(progress.isAbout(FLUTE, first));
            new QuestState(quest, player, State.STARTED);
            answers.add(progress.knows(FLUTE));
            answers.add(progress.isAbout(FLUTE, first));
            progress.remember(FLUTE, first);
            answers.add(progress.knows(FLUTE));
            answers.add(progress.isAbout(FLUTE, first));
            answers.add(progress.isAbout(FLUTE, second));
            progress.remember(FLUTE, second);
            answers.add(progress.isAbout(FLUTE, first));
            answers.add(progress.isAbout(FLUTE, second));
            return answers;
        });

        assertThat(actual).containsExactly(false, false, false, false, true, true, false, false, true);
    }

    @ParameterizedTest(name = "{0}: its quest items go {1} times")
    @CsvSource({"never begun, 1", "asked about, 1", "begun, 1", "done, 0"})
    void complete_shouldMarkTheQuestDone_withoutASound(String before, int cleanings) {
        final Errand errand = new Errand();
        final Player player = mock(Player.class);
        final ClientPort port = mock(ClientPort.class);
        when(player.getPort()).thenReturn(port);
        when(player.getQuestState(anyString()))
                .thenAnswer(call -> QuestLog.stateOf(player, call.<String>getArgument(0)));

        WorldLoopExtension.runInPass(() -> {
            QuestStates.KEY.attach(player, new QuestStates(List.of()));
            ScriptManager.getInstance().addNewQuest(errand);
            switch (before) {
                case "asked about" -> errand.newQuestState(player);
                case "begun" -> {
                    errand.newQuestState(player).setState(State.STARTED);
                    player.getQuestState("Errand").setCond(3);
                }
                case "done" -> errand.newQuestState(player).setState(State.COMPLETED);
                default -> {}
            }
            clearInvocations(player, port);

            new Quests().complete(player, Errand.class);

            assertThat(player.getQuestState("Errand").isCompleted()).isTrue();
            assertThat(player.getQuestState("Errand").getCond()).isZero();
        });

        assertThat(errand.cleanings).isEqualTo(cleanings);
        verify(player, never()).tell(any(SoundPlayed.class));
    }

    private static final class Errand extends Quest {
        private int cleanings;

        private Errand() {
            super(999, "Errand");
        }

        @Override
        public void removeRegisteredQuestItems(Player player) {
            cleanings++;
        }
    }
}
