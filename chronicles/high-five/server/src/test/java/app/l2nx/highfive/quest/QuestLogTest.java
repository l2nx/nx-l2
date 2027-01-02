/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.repository.CharacterQuestRepository;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.QUEST")
class QuestLogTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
    private static final String GUARD = "Q00257_TheGuardIsBusy";
    private static final String ERRAND = "Q00258_BringWolfPelts";
    private static final String GONE = "Q00999_Gone";
    private static final Map<String, Integer> NUMBERS = Map.ofEntries(entry(GUARD, 257), entry(ERRAND, 258));
    private static final int PELT = 702;

    private final CharacterQuestRepository stored = mock(CharacterQuestRepository.class);
    private final QuestTable table = new QuestTable(stored);
    private final QuestLog log = new QuestLog(table);
    private final Quests quests = new Quests();
    private final ChangedSetting<QuestSettings> autodelete = ChangedSetting.of(GameSettings.QUEST);
    private ScriptPlay play;
    private Player player;

    /** Its end takes the pelts away. */
    private record Hunt(Quests quests, String name) implements Script {
        @Override
        public void register(ScriptRegistration on) {
            quests.define(on, NUMBERS.get(name)).items(PELT);
        }
    }

    private static CharacterQuestVariable row(String quest, String name, String content) {
        return CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(CHARACTER_ID)
                        .questName(quest)
                        .name(name)
                        .build())
                .content(content)
                .build();
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Hunt(quests, GUARD));
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Hunt(quests, ERRAND)));
        player = play.player();
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
    }

    @AfterEach
    void tearDown() {
        play.close();
        autodelete.close();
    }

    private void verifyThePeltsWent() {
        verify(player.getInventory()).planTake(eq(PELT), eq(-1L), eq(true), any());
    }

    private void load(CharacterQuestVariable... rows) {
        when(stored.findAllByCharacterIds(List.of(CHARACTER_ID))).thenReturn(List.of(rows));
        log.loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
    }

    @Nested
    class Open {
        @Test
        void open_shouldMakeTheStatesFromTheRows_whateverTheirOrder() {
            WorldLoopExtension.runInPass(() -> {
                load(row(GUARD, "cond", "2"), row(GUARD, "<state>", "Started"));
                QuestLog.open(player);

                assertThat(quests.byName(player, GUARD).isAtStep(2)).isTrue();
                assertThat(QuestLog.startedBy(player))
                        .extracting(quest -> quest.getName())
                        .containsExactly(GUARD);
            });
        }

        @ParameterizedTest
        @CsvSource({"Start, Start", "Started, Started", "Completed, Completed", "Finished, Start"})
        void open_shouldTakeAnUnknownStage_asNotBegun(String stored, String expected) {
            WorldLoopExtension.runInPass(() -> {
                load(row(GUARD, "<state>", stored));
                QuestLog.open(player);

                assertThat(table.rows(player)).containsExactly(row(GUARD, "<state>", expected));
            });
        }
    }

    @Nested
    class Show {
        @Test
        void show_shouldTellTheStartedQuests_withTheirSteps() {
            WorldLoopExtension.runInPass(() -> {
                load(row(GUARD, "<state>", "Started"), row(GUARD, "cond", "2"));
                QuestLog.open(player);

                QuestLog.show(player);
            });

            verify(player).tell(new QuestLogShown(List.of(new QuestLogShown.Entry(257, 2, 0))));
        }

        @Test
        void step_shouldTellTheLogAndMarkTheQuest_withTheStepsDone_whenOneIsSkipped() {
            final int steps1And4 = 0x80000009;
            WorldLoopExtension.runInPass(() -> {
                load(row(GUARD, "<state>", "Started"), row(GUARD, "cond", "1"));
                QuestLog.open(player);

                quests.byName(player, GUARD).advanceQuietlyTo(4);
            });

            final InOrder order = inOrder(player);
            order.verify(player).tell(new QuestLogShown(List.of(new QuestLogShown.Entry(257, 4, steps1And4))));
            order.verify(player).tell(new QuestMarked(257, 4));
        }
    }

    @Nested
    class Abandon {
        private MockedStatic<RefusalLog> refusals;

        @BeforeEach
        void watchTheRefusals() {
            refusals = mockStatic(RefusalLog.class);
        }

        @AfterEach
        void close() {
            refusals.close();
        }

        private void abandon(int questId, CharacterQuestVariable... rows) {
            WorldLoopExtension.runInPass(() -> {
                load(rows);
                QuestLog.open(player);
                QuestLog.abandon(player, questId);
            });
        }

        private void assertRefused(int questId) {
            refusals.verify(() -> RefusalLog.write(player, ImpossibleRequest.ABANDON_QUEST, "the quest " + questId));
            verify(player, never()).tell(any(ViewEvent.class));
        }

        @Test
        void abandon_shouldForgetTheQuest_andTellTheLog() {
            abandon(258, row(ERRAND, "<state>", "Started"), row(ERRAND, "cond", "2"));

            WorldLoopExtension.runInPass(
                    () -> assertThat(QuestLog.has(player, ERRAND)).isFalse());
            verifyThePeltsWent();
            // Once by the exit of the quest, once as the answer to the client.
            verify(player, times(2)).tell(new QuestLogShown(List.of()));
            refusals.verifyNoInteractions();
        }

        @Test
        void abandon_shouldKeepACompletedQuest() {
            abandon(258, row(ERRAND, "<state>", "Completed"));

            WorldLoopExtension.runInPass(
                    () -> assertThat(QuestLog.isCompleted(player, ERRAND)).isTrue());
            assertRefused(258);
        }

        @ParameterizedTest
        @ValueSource(ints = {258, 255, 0, -1})
        void abandon_shouldBeRefused_forAQuestThePlayerDoesNotHave(int questId) {
            abandon(questId);

            assertRefused(questId);
        }
    }

    @Nested
    class Questions {
        private void open(CharacterQuestVariable... rows) {
            load(rows);
            QuestLog.open(player);
        }

        @ParameterizedTest
        @CsvSource({", false", "Start, false", "Started, false", "Completed, true"})
        void isCompleted_shouldHoldForACompletedQuestAlone(String stage, boolean expected) {
            WorldLoopExtension.runInPass(() -> {
                if (stage == null) {
                    open();
                } else {
                    open(row(GUARD, "<state>", stage));
                }

                assertThat(QuestLog.isCompleted(player, GUARD)).isEqualTo(expected);
            });
        }

        @Test
        void drop_shouldForgetAStartedQuest_withoutASound() {
            WorldLoopExtension.runInPass(() -> {
                open(row(GUARD, "<state>", "Started"), row(GUARD, "cond", "2"));

                QuestLog.drop(player, GUARD);

                assertThat(table.rows(player)).isEmpty();
            });
            verifyThePeltsWent();
            verify(player).tell(new QuestLogShown(List.of()));
            verify(player, never()).tell(any(SoundPlayed.class));
        }

        @Test
        void drop_shouldDoNothing_forAQuestThatIsNotStarted() {
            final CharacterQuestVariable completed = row(GUARD, "<state>", "Completed");
            WorldLoopExtension.runInPass(() -> {
                open(completed);

                QuestLog.drop(player, GUARD);
                QuestLog.drop(player, GONE);

                assertThat(table.rows(player)).containsExactly(completed);
            });
            verify(player, never()).tell(any(ViewEvent.class));
        }

        @ParameterizedTest
        @CsvSource({"Start, 0", "Started, 1", "Completed, 0"})
        void countStarted_shouldCountTheStartedQuests(String stage, int expected) {
            WorldLoopExtension.runInPass(() -> {
                open(row(GUARD, "<state>", stage));

                assertThat(QuestLog.countStarted(player)).isEqualTo(expected);
            });
        }
    }

    @Nested
    class Rows {
        private final CharacterQuestVariable state = row(GUARD, "<state>", "Started");
        private final CharacterQuestVariable cond = row(GUARD, "cond", "1");

        @Test
        void rows_shouldBeTheStoredOnes_untilTheLogIsOpened() {
            WorldLoopExtension.runInPass(() -> {
                load(state, cond);

                assertThat(table.rows(player)).containsExactly(state, cond);
            });
        }

        @Test
        void rows_shouldCarryTheStatesAndVariablesOfMemory() {
            WorldLoopExtension.runInPass(() -> {
                load();
                QuestLog.open(player);
                QuestPlay.startAt(player, GUARD, 1);
                QuestPlay.write(player, GUARD, "blank", " ");

                assertThat(table.rows(player)).containsExactlyInAnyOrder(state, cond, row(GUARD, "blank", null));
            });
        }

        @Test
        void rows_shouldKeepThoseOfAQuestNoScriptHolds() {
            autodelete.to("forgets-unknown=false");
            WorldLoopExtension.runInPass(() -> {
                load(row(GONE, "<state>", "Started"), row(GONE, "cond", "1"));
                QuestLog.open(player);

                assertThat(table.rows(player))
                        .containsExactlyInAnyOrder(row(GONE, "<state>", "Started"), row(GONE, "cond", "1"));
            });
        }

        @Test
        void rows_shouldDropThoseOfAQuestNoScriptHolds_whenInvalidQuestDataIsDeleted() {
            autodelete.to("forgets-unknown=true");
            WorldLoopExtension.runInPass(() -> {
                load(row(GONE, "<state>", "Started"), row(GONE, "cond", "1"));
                QuestLog.open(player);

                assertThat(table.rows(player)).isEmpty();
            });
        }
    }

    @Nested
    class VariablesOf {
        @Test
        void variablesOf_shouldLeaveOutTheStateAndOtherQuests() {
            WorldLoopExtension.runInPass(() -> {
                load(
                        row(GUARD, "<state>", "Started"),
                        row(GUARD, "cond", "2"),
                        row(GUARD, "note", null),
                        row(GONE, "cond", "1"));

                assertThat(QuestLog.variablesOf(player, GUARD))
                        .containsOnlyKeys("cond", "note")
                        .containsEntry("cond", "2")
                        .containsEntry("note", null);
            });
        }
    }
}
