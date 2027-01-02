/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What the client is told was recorded from {@code //setcharquest} before its orders went through {@link QuestEdits}. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestEditsTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");
    private static final String GUARD = "Q00257_TheGuardIsBusy";
    private static final int NUMBER = 257;
    private static final int PELT = 702;
    private static final CharacterQuestVariable CREATED = row("<state>", "Start");
    private static final CharacterQuestVariable STARTED = row("<state>", "Started");
    private static final CharacterQuestVariable COMPLETED = row("<state>", "Completed");
    private static final CharacterQuestVariable AT_STEP_2 = row("cond", "2");
    private static final CharacterQuestVariable NOTE = row("note", "x");
    /** The game begins on 2026-01-05 at 12:00. */
    private static final CharacterQuestVariable UNTIL_THE_NEXT_DAY =
            row("restartTime", "" + Instant.parse("2026-01-06T06:30:00Z").toEpochMilli());

    private static final QuestLogShown EMPTY_LOG = new QuestLogShown(List.of());

    private final List<ViewEvent> told = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    /** A daily one: who has done it may begin it again the next day. */
    private record Hunt(Quests quests, String name) implements Script {
        @Override
        public void register(ScriptRegistration on) {
            final QuestRegistration quest = quests.define(on, NUMBER).items(PELT);
            quest.repeatDaily();
        }
    }

    private static CharacterQuestVariable row(String name, String content) {
        return CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(CHARACTER_ID)
                        .questName(GUARD)
                        .name(name)
                        .build())
                .content(content)
                .build();
    }

    private static QuestLogShown logAt(int step, int stepsDoneMask) {
        return new QuestLogShown(List.of(new QuestLogShown.Entry(NUMBER, step, stepsDoneMask)));
    }

    private static QuestMarked markOf(int step) {
        return new QuestMarked(NUMBER, step);
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Hunt(new Quests(), GUARD));
        player = play.player();
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
        doAnswer(call -> {
                    told.add(call.getArgument(0));
                    return null;
                })
                .when(player)
                .tell(any(ViewEvent.class));
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    private void edit(List<CharacterQuestVariable> before, Runnable order, CharacterQuestVariable... after) {
        WorldLoopExtension.runInPass(() -> {
            QuestPlay.openLog(player, before);
            order.run();
            assertThat(QuestTable.rowsOf(player)).containsExactlyInAnyOrder(after);
        });
    }

    private void verifyThePeltsWent() {
        verify(player.getInventory()).planTake(eq(PELT), eq(-1L), eq(true), any());
    }

    private void verifyThePeltsStayed() {
        verify(player.getInventory(), never()).planTake(eq(PELT), eq(-1L), eq(true), any());
    }

    @ParameterizedTest
    @CsvSource({"257, Q00257_TheGuardIsBusy", "0,"})
    void nameOf_shouldBeTheNameOfTheNumber_andNullForNone(int questId, String expected) {
        WorldLoopExtension.runInPass(
                () -> assertThat(QuestEdits.nameOf(questId)).isEqualTo(expected));
    }

    @Nested
    class Anew {
        private static Stream<List<CharacterQuestVariable>> whateverThePlayerHad() {
            return Stream.of(List.of(), List.of(CREATED), List.of(STARTED, AT_STEP_2, NOTE), List.of(COMPLETED, NOTE));
        }

        @ParameterizedTest
        @MethodSource("whateverThePlayerHad")
        void begin_shouldStartAtTheFirstStep_withNothingOfBefore(List<CharacterQuestVariable> before) {
            edit(before, () -> QuestEdits.begin(player, NUMBER), STARTED, row("cond", "1"));

            assertThat(told).containsExactly(logAt(0, 0), logAt(1, 0), markOf(1), logAt(1, 0), markOf(1));
        }

        @ParameterizedTest
        @MethodSource("whateverThePlayerHad")
        void complete_shouldLeaveTheQuestDone_withNothingOfBefore(List<CharacterQuestVariable> before) {
            edit(before, () -> QuestEdits.complete(player, NUMBER), COMPLETED, UNTIL_THE_NEXT_DAY);

            assertThat(told).containsExactly(logAt(0, 0), EMPTY_LOG, EMPTY_LOG, markOf(0));
            verifyThePeltsWent();
        }
    }

    @Nested
    class End {
        @Test
        void end_shouldForgetAStartedQuest_whenItIsToBeBegunAgain() {
            edit(List.of(STARTED, AT_STEP_2, NOTE), () -> QuestEdits.end(player, GUARD, true));

            assertThat(told).containsExactly(EMPTY_LOG);
            verifyThePeltsWent();
        }

        @Test
        void end_shouldLeaveAStartedQuestCompleted_withoutItsValues() {
            edit(
                    List.of(STARTED, AT_STEP_2, NOTE),
                    () -> QuestEdits.end(player, GUARD, false),
                    COMPLETED,
                    UNTIL_THE_NEXT_DAY);

            assertThat(told).containsExactly(EMPTY_LOG);
            verifyThePeltsWent();
        }

        @ParameterizedTest
        @CsvSource({"Start, true", "Start, false", "Completed, true", "Completed, false"})
        void end_shouldDoNothing_forAQuestThatIsNotStarted(String stage, boolean forgets) {
            final CharacterQuestVariable notStarted = row("<state>", stage);

            edit(List.of(notStarted, NOTE), () -> QuestEdits.end(player, GUARD, forgets), notStarted, NOTE);

            assertThat(told).isEmpty();
            verifyThePeltsStayed();
        }
    }

    @Nested
    class Delete {
        @Test
        void delete_shouldEndAStartedQuest_andTellTheLogOnceMore() {
            edit(List.of(STARTED, AT_STEP_2, NOTE), () -> QuestEdits.delete(player, GUARD));

            assertThat(told).containsExactly(EMPTY_LOG, EMPTY_LOG, markOf(0));
            verifyThePeltsWent();
        }

        @ParameterizedTest
        @ValueSource(strings = {"Start", "Completed"})
        void delete_shouldForgetAQuestThatIsNotStarted(String stage) {
            edit(List.of(row("<state>", stage), NOTE), () -> QuestEdits.delete(player, GUARD));

            assertThat(told).containsExactly(EMPTY_LOG, markOf(0));
            verifyThePeltsStayed();
        }
    }

    @Nested
    class Values {
        @Test
        void write_shouldKeepTheValue_andTellTheLogAndTheStep() {
            edit(
                    List.of(STARTED, AT_STEP_2, NOTE),
                    () -> QuestEdits.write(player, GUARD, "note", "y"),
                    STARTED,
                    AT_STEP_2,
                    row("note", "y"));

            assertThat(told).containsExactly(logAt(2, 0), markOf(2));
        }

        /** The stage has orders of its own, and a second row under its name could not be stored. */
        @Test
        void write_shouldDoNothing_underTheNameOfTheStage() {
            edit(
                    List.of(STARTED, AT_STEP_2),
                    () -> QuestEdits.write(player, GUARD, "<state>", "Completed"),
                    STARTED,
                    AT_STEP_2);

            assertThat(told).isEmpty();
        }

        @Test
        void write_shouldTellTheStepTwice_whenItIsAnotherOne() {
            edit(
                    List.of(STARTED, AT_STEP_2),
                    () -> QuestEdits.write(player, GUARD, "cond", "3"),
                    STARTED,
                    row("cond", "3"));

            assertThat(told).containsExactly(logAt(3, 0), markOf(3), logAt(3, 0), markOf(3));
        }

        @Test
        void write_shouldKeepTheStepsDone_whenItSkipsSome() {
            final int steps1And2And5 = 0x80000013;

            edit(
                    List.of(STARTED, AT_STEP_2),
                    () -> QuestEdits.write(player, GUARD, "cond", "5"),
                    STARTED,
                    row("cond", "5"),
                    row("__compltdStateFlags", Integer.toString(steps1And2And5)));

            assertThat(told).containsExactly(logAt(5, steps1And2And5), markOf(5), logAt(5, steps1And2And5), markOf(5));
        }

        @ParameterizedTest
        @ValueSource(strings = {"0", "x"})
        void write_shouldLeaveAQuestWithoutAStep_whenTheValueIsNone(String step) {
            edit(
                    List.of(STARTED, AT_STEP_2),
                    () -> QuestEdits.write(player, GUARD, "cond", step),
                    STARTED,
                    row("cond", step));

            assertThat(told).containsExactly(logAt(0, 0), logAt(0, 0), markOf(0));
        }

        @Test
        void write_shouldStoreTheStepOfACompletedQuest_whichStaysOutOfTheLog() {
            edit(List.of(COMPLETED), () -> QuestEdits.write(player, GUARD, "cond", "1"), COMPLETED, row("cond", "1"));

            assertThat(told).containsExactly(EMPTY_LOG, markOf(1), EMPTY_LOG, markOf(0));
        }

        @Test
        void erase_shouldForgetTheValue_andTellTheLogAndTheStep() {
            edit(List.of(STARTED, AT_STEP_2, NOTE), () -> QuestEdits.erase(player, GUARD, "note"), STARTED, AT_STEP_2);

            assertThat(told).containsExactly(logAt(2, 0), markOf(2));
        }

        @Test
        void erase_shouldLeaveAQuestWithoutAStep() {
            edit(List.of(STARTED, AT_STEP_2, NOTE), () -> QuestEdits.erase(player, GUARD, "cond"), STARTED, NOTE);

            assertThat(told).containsExactly(logAt(0, 0), markOf(0));
        }
    }

    @Test
    void orders_shouldDoNothing_forAQuestThePlayerDoesNotHave() {
        edit(List.of(), () -> {
            QuestEdits.end(player, GUARD, true);
            QuestEdits.end(player, GUARD, false);
            QuestEdits.delete(player, GUARD);
            QuestEdits.write(player, GUARD, "cond", "2");
            QuestEdits.erase(player, GUARD, "cond");
            assertThat(QuestEdits.stageOf(player, GUARD)).isNull();
            assertThat(QuestEdits.valueOf(player, GUARD, "cond")).isNull();
        });

        assertThat(told).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"Start, CREATED", "Started, STARTED", "Completed, COMPLETED"})
    void stageOf_shouldNameTheStage_withTheWordOfItsRow(String stored, QuestStage expected) {
        final CharacterQuestVariable stage = row("<state>", stored);

        edit(
                List.of(stage, NOTE),
                () -> {
                    assertThat(QuestEdits.stageOf(player, GUARD)).isEqualTo(expected);
                    assertThat(expected.getStored()).isEqualTo(stored);
                    assertThat(QuestEdits.valueOf(player, GUARD, "note")).isEqualTo("x");
                    assertThat(QuestEdits.valueOf(player, GUARD, "cond")).isNull();
                },
                stage,
                NOTE);
    }
}
