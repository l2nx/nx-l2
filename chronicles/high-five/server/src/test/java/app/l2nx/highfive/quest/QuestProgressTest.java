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
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.model.QuestStates;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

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

    /** A quest of the log alone, begun without a word of the player. */
    @Nested
    class OfTheLog {
        private static final String QUEST = "Q00998_OfTheLog";
        private static final int NUMBER = 998;

        private final Player player = mock(Player.class);
        private final Quests quests = new Quests();

        @BeforeEach
        void defineIt() {
            when(player.getCharacterId()).thenReturn(new UUID(0, 1));
            when(player.getQuestState(anyString()))
                    .thenAnswer(call -> QuestLog.stateOf(player, call.<String>getArgument(0)));
            WorldLoopExtension.runInPass(() -> {
                final QuestStates states = new QuestStates(List.of());
                states.setOpen(true);
                QuestStates.KEY.attach(player, states);
                quests.defineForTheLog(QUEST, NUMBER);
            });
        }

        private QuestProgress progress() {
            return quests.byName(player, QUEST);
        }

        private void comeTo(String before) {
            switch (before) {
                case "completed" -> {
                    progress().startUnasked();
                    progress().finishQuietly();
                }
                case "at step 2" -> {
                    progress().startUnasked();
                    progress().advanceQuietlyTo(2);
                }
                case "given up" -> {
                    progress().startUnasked();
                    progress().drop();
                }
                default -> {}
            }
        }

        private Map<String, String> stored() {
            return QuestTable.rowsOf(player).stream()
                    .collect(Collectors.toMap(row -> row.id().name(), CharacterQuestVariable::content));
        }

        private void begins(String before, Consumer<QuestProgress> how, Map<String, String> expectedRows) {
            WorldLoopExtension.runInPass(() -> {
                comeTo(before);
                clearInvocations(player);

                how.accept(progress());

                assertThat(progress().isAtStep(1)).isTrue();
                assertThat(stored()).isEqualTo(expectedRows);
            });
            verify(player).tell(new QuestMarked(NUMBER, 1));
            verify(player, never()).tell(any(SoundPlayed.class));
        }

        @ParameterizedTest
        @ValueSource(strings = {"fresh", "completed"})
        void startUnasked_shouldBeginAndStoreIt_withoutASound(String before) {
            begins(before, QuestProgress::startUnasked, Map.of(QuestTable.STATE, "Started", "cond", "1"));
        }

        @Test
        void startForNow_shouldStoreTheStepAlone_ofAFreshQuest() {
            begins("fresh", QuestProgress::startForNow, Map.of("cond", "1"));
        }

        @Test
        void startForNow_shouldLeaveACompletedQuestCompleted_inWhatIsStored() {
            begins("completed", QuestProgress::startForNow, Map.of(QuestTable.STATE, "Completed", "cond", "1"));
        }

        @ParameterizedTest(name = "for now: {0}")
        @ValueSource(booleans = {true, false})
        void start_shouldDoNothing_forAStartedQuest(boolean forNow) {
            WorldLoopExtension.runInPass(() -> {
                comeTo("at step 2");
                clearInvocations(player);

                if (forNow) {
                    progress().startForNow();
                } else {
                    progress().startUnasked();
                }

                assertThat(progress().isAtStep(2)).isTrue();
            });
            verify(player, never()).tell(any(ViewEvent.class));
        }

        @ParameterizedTest
        @CsvSource({"fresh, false", "at step 2, true", "completed, true", "given up, false"})
        void everBegan_shouldHold_whileThePlayerHasAStateOfTheQuest(String before, boolean expected) {
            WorldLoopExtension.runInPass(() -> {
                comeTo(before);

                assertThat(progress().everBegan()).isEqualTo(expected);
            });
        }

        /** Its script alone ends it. */
        @Test
        void questOfTheLog_shouldGoOn_whenThePlayerGivesItUp() {
            WorldLoopExtension.runInPass(() -> {
                progress().startUnasked();
                clearInvocations(player);

                QuestLog.abandon(player, NUMBER);

                assertThat(progress().isStarted()).isTrue();
                verify(player).tell(new QuestLogShown(List.of(new QuestLogShown.Entry(NUMBER, 1, 0))));
            });
        }

        @Test
        void defineForTheLog_shouldShowTheQuestToTheClientByItsNumber() {
            WorldLoopExtension.runInPass(() -> {
                progress().startForNow();

                assertThat(QuestLog.entriesOf(player)).containsExactly(new QuestLogShown.Entry(NUMBER, 1, 0));
            });
        }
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
