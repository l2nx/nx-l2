/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import app.l2nx.highfive.quest.repository.QuestTable;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestProgressTest {
    /** The tests of a daily quest move the clock. */
    @RegisterExtension
    private static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final UUID CHARACTER_ID = new UUID(0, 1);
    private static final String ERRAND = "Errand";
    private static final int NUMBER_OF_THE_ERRAND = 996;
    private static final String DAILY = "DailyErrand";
    private static final int PELT = 702;
    private static final QuestSubject FLUTE = QuestSubject.named("flute");
    private static final ViewEvent ACCEPTED = new SoundPlayed("ItemSound.quest_accept");
    private static final ViewEvent NEXT_STEP = new SoundPlayed("ItemSound.quest_middle");
    private static final ViewEvent FINISHED = new SoundPlayed("ItemSound.quest_finish");

    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    /** Its end takes the pelts away. */
    @RequiredArgsConstructor
    private static final class Errand implements Script {
        private final Quests quests;

        @Override
        public void register(ScriptRegistration on) {
            quests.define(on, NUMBER_OF_THE_ERRAND).items(PELT);
        }
    }

    @RequiredArgsConstructor
    private static final class DailyErrand implements Script {
        private final Quests quests;

        @Override
        public void register(ScriptRegistration on) {
            quests.define(on, 997).repeatDaily();
        }
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Errand(quests));
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new DailyErrand(quests)));
        player = character();
    }

    @AfterEach
    void close() {
        play.close();
    }

    private Player character() {
        final Player character = play.player();
        when(character.getCharacterId()).thenReturn(CHARACTER_ID);
        return character;
    }

    /** The same character, out of the game and in again. */
    private void leaveAndComeBack() {
        final Player returned = character();
        WorldLoopExtension.runInPass(() -> QuestPlay.openLog(returned, QuestTable.rowsOf(player)));
        player = returned;
    }

    private void enterWith(Map<String, String> rows) {
        final List<CharacterQuestVariable> stored = new ArrayList<>();
        rows.forEach((name, content) -> stored.add(CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(CHARACTER_ID)
                        .questName(ERRAND)
                        .name(name)
                        .build())
                .content(content)
                .build()));
        WorldLoopExtension.runInPass(() -> QuestPlay.openLog(player, stored));
    }

    private QuestProgress errand() {
        return quests.byName(player, ERRAND);
    }

    /** The rows of the one quest the player has. */
    private static Map<String, String> storedOf(Player player) {
        final Map<String, String> rows = new HashMap<>();
        QuestTable.rowsOf(player).forEach(row -> rows.put(row.id().name(), row.content()));
        return rows;
    }

    private Map<String, String> stored() {
        return WorldLoopExtension.callInPass(() -> storedOf(player));
    }

    /** What the client is told meanwhile, in this order. */
    private List<ViewEvent> toldBy(Runnable action) {
        clearInvocations(player);
        WorldLoopExtension.runInPass(action);
        final ArgumentCaptor<ViewEvent> told = ArgumentCaptor.forClass(ViewEvent.class);
        verify(player, atLeast(0)).tell(told.capture());
        return told.getAllValues();
    }

    private static ViewEvent emptyLog() {
        return new QuestLogShown(List.of());
    }

    private static ViewEvent logAt(int step) {
        return logAt(step, 0);
    }

    private static ViewEvent logAt(int step, int stepsDoneMask) {
        return new QuestLogShown(List.of(new QuestLogShown.Entry(NUMBER_OF_THE_ERRAND, step, stepsDoneMask)));
    }

    private static ViewEvent markedAt(int step) {
        return new QuestMarked(NUMBER_OF_THE_ERRAND, step);
    }

    private void verifyThePeltsWent(int times) {
        verify(player.getInventory(), times(times)).planTake(eq(PELT), eq(-1L), eq(true), any());
    }

    @Test
    void quest_shouldBeAboutTheLastOneItRemembers_andNobodyBefore() {
        final UUID first = new UUID(0, 1);
        final UUID second = new UUID(0, 2);

        final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
            final QuestProgress progress = errand();
            final List<Boolean> answers = new ArrayList<>();
            answers.add(progress.knows(FLUTE));
            answers.add(progress.isAbout(FLUTE, first));
            progress.startUnasked();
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
    @CsvSource({"never begun, 1", "begun for now in an earlier game, 1", "begun, 1", "done, 0"})
    void complete_shouldMarkTheQuestDone_withoutASound(String before, int cleanings) {
        switch (before) {
            case "begun for now in an earlier game" -> enterWith(Map.of("cond", "1"));
            case "begun" -> play.startQuest(player, ERRAND, 3);
            case "done" -> play.finishQuest(player, ERRAND);
            default -> {}
        }

        final List<ViewEvent> told = toldBy(() -> quests.complete(player, Errand.class));

        assertThat(stored()).isEqualTo(Map.of("<state>", "Completed"));
        assertThat(play.stepOf(player, ERRAND)).isZero();
        verifyThePeltsWent(cleanings);
        assertThat(told).doesNotHaveAnyElementsOfTypes(SoundPlayed.class);
    }

    @Test
    void complete_shouldTellTheLogOfTheBeginAndOfTheEnd_orOfTheEndAlone() {
        assertThat(toldBy(() -> quests.complete(player, Errand.class))).containsExactly(logAt(0), emptyLog());

        play.startQuest(player, ERRAND, 3);

        assertThat(toldBy(() -> quests.complete(player, Errand.class))).containsExactly(emptyLog());
    }

    @Test
    void complete_shouldLeaveADailyQuestDoneForGood() {
        WorldLoopExtension.runInPass(() -> quests.complete(player, DailyErrand.class));

        assertThat(stored()).isEqualTo(Map.of("<state>", "Completed"));
    }

    @Nested
    class Begin {
        static Stream<Arguments> ways() {
            return Stream.of(
                    Arguments.of(
                            "start",
                            (Consumer<QuestProgress>) QuestProgress::start,
                            List.of(emptyLog(), markedAt(1), logAt(1), ACCEPTED)),
                    Arguments.of(
                            "startUnasked",
                            (Consumer<QuestProgress>) QuestProgress::startUnasked,
                            List.of(logAt(0), logAt(1), markedAt(1))));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("ways")
        void begin_shouldStoreTheStageAndTheStep_andTellThem(
                String way, Consumer<QuestProgress> begin, List<ViewEvent> expected) {
            final List<ViewEvent> told = toldBy(() -> begin.accept(errand()));

            assertThat(told).isEqualTo(expected);
            assertThat(stored()).isEqualTo(Map.of("<state>", "Started", "cond", "1"));
        }

        static Stream<Arguments> waysOnceMore() {
            return Stream.of(
                    Arguments.of(
                            "start",
                            (Consumer<QuestProgress>) QuestProgress::start,
                            List.of(emptyLog(), emptyLog(), markedAt(1), logAt(1), ACCEPTED)),
                    Arguments.of(
                            "startUnasked",
                            (Consumer<QuestProgress>) QuestProgress::startUnasked,
                            List.of(logAt(0), logAt(1), markedAt(1))));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("waysOnceMore")
        void begin_shouldBeginOnceMore_whenTheQuestIsDone(
                String way, Consumer<QuestProgress> begin, List<ViewEvent> expected) {
            play.finishQuest(player, ERRAND);

            final List<ViewEvent> told = toldBy(() -> begin.accept(errand()));

            assertThat(told).isEqualTo(expected);
            assertThat(stored()).isEqualTo(Map.of("<state>", "Started", "cond", "1"));
        }

        @Test
        void start_shouldDoNothing_forAStartedQuest() {
            play.startQuest(player, ERRAND, 1);
            WorldLoopExtension.runInPass(() -> errand().advanceQuietlyTo(2));

            assertThat(toldBy(() -> errand().start())).isEmpty();
            assertThat(stored()).isEqualTo(Map.of("<state>", "Started", "cond", "2"));
        }
    }

    @Nested
    class Advance {
        @Test
        void advanceTo_shouldTellTheLog_thenTheMark_thenTheSound() {
            play.startQuest(player, ERRAND, 1);

            assertThat(toldBy(() -> errand().advanceTo(2))).containsExactly(logAt(2), markedAt(2), NEXT_STEP);
            assertThat(toldBy(() -> errand().advanceQuietlyTo(3))).containsExactly(logAt(3), markedAt(3));
            assertThat(toldBy(() -> errand().advanceTo(3))).as("the same step").containsExactly(NEXT_STEP);
        }

        @Test
        void advance_shouldDoNothing_whenTheQuestIsDone() {
            play.finishQuest(player, ERRAND);

            final List<ViewEvent> told = toldBy(() -> {
                errand().advanceTo(2);
                errand().advanceQuietlyTo(3);
            });

            assertThat(told).isEmpty();
            assertThat(stored()).isEqualTo(Map.of("<state>", "Completed"));
        }

        /** The highest bit says that a step was skipped. Steps 1 and 2 never come with a mask, unless step 1 was skipped. */
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "a step after the other, 1 2 3 4, 0",
            "one is skipped, 1 4, 0x80000009",
            "then comes the next, 1 4 5, 0x80000019",
            "then it goes back, 1 4 5 4, 0x80000009",
            "it goes back before the skipped one, 1 2 3 4 6 4, 0",
            "it goes back to the second, 1 4 2, 0",
            "it goes back to a skipped one, 1 4 5 3, 0x80000001",
            "the first is skipped, 2 3, 0x80000007",
            "a step the mask has no bit for, 1 4 31 32, 0",
            "such a step skips some, 1 4 40, 0x8000008F"
        })
        void advance_shouldKeepWhichStepsWereDone(String course, String steps, String expectedMask) {
            final int mask = Long.decode(expectedMask).intValue();
            final List<Integer> way =
                    Stream.of(steps.split(" ")).map(Integer::valueOf).toList();
            final int last = way.getLast();
            play.startQuest(player, ERRAND, way.getFirst());
            WorldLoopExtension.runInPass(() -> way.subList(1, way.size() - 1).forEach(errand()::advanceQuietlyTo));

            final List<ViewEvent> told = toldBy(() -> errand().advanceQuietlyTo(last));

            assertThat(told).containsExactly(logAt(last, mask), markedAt(last));
            final Map<String, String> expected = new HashMap<>(Map.of("<state>", "Started", "cond", "" + last));
            if (mask != 0) {
                expected.put("__compltdStateFlags", "" + mask);
            }
            assertThat(stored()).isEqualTo(expected);
        }
    }

    @Nested
    class End {
        private static final Map<String, String> COMPLETED = Map.of("<state>", "Completed");

        static Stream<Arguments> ways() {
            return Stream.of(
                    Arguments.of(
                            "finish",
                            (Consumer<QuestProgress>) QuestProgress::finish,
                            COMPLETED,
                            List.of(emptyLog(), FINISHED)),
                    Arguments.of(
                            "finishQuietly",
                            (Consumer<QuestProgress>) QuestProgress::finishQuietly,
                            COMPLETED,
                            List.of(emptyLog())),
                    Arguments.of(
                            "finishRepeatable",
                            (Consumer<QuestProgress>) QuestProgress::finishRepeatable,
                            Map.of(),
                            List.of(emptyLog(), FINISHED)),
                    Arguments.of("drop", (Consumer<QuestProgress>) QuestProgress::drop, Map.of(), List.of(emptyLog())));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("ways")
        void end_shouldTakeTheItems_forgetEveryValue_andTellTheLogOnce(
                String way, Consumer<QuestProgress> end, Map<String, String> expectedRows, List<ViewEvent> expected) {
            play.startQuest(player, ERRAND, 4);
            WorldLoopExtension.runInPass(() -> errand().set(QuestCounter.named("kills"), 7));

            final List<ViewEvent> told = toldBy(() -> end.accept(errand()));

            assertThat(told).isEqualTo(expected);
            assertThat(stored()).isEqualTo(expectedRows);
            verifyThePeltsWent(1);
        }

        @Test
        void end_shouldTakeTheItems_beforeTheClientIsTold() {
            play.startQuest(player, ERRAND, 4);
            clearInvocations(player);

            WorldLoopExtension.runInPass(() -> errand().finish());

            final InOrder order = inOrder(player, player.getInventory());
            order.verify(player.getInventory()).planTake(eq(PELT), eq(-1L), eq(true), any());
            order.verify(player).tell(emptyLog());
        }

        static Stream<Arguments> waysOnceMore() {
            return Stream.of(
                    Arguments.of("finish", (Consumer<QuestProgress>) QuestProgress::finish, List.of(FINISHED)),
                    Arguments.of("finishQuietly", (Consumer<QuestProgress>) QuestProgress::finishQuietly, List.of()),
                    Arguments.of(
                            "finishRepeatable",
                            (Consumer<QuestProgress>) QuestProgress::finishRepeatable,
                            List.of(FINISHED)),
                    Arguments.of("drop", (Consumer<QuestProgress>) QuestProgress::drop, List.of()));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("waysOnceMore")
        void end_shouldPlayItsSoundAlone_whenTheQuestIsDone(
                String way, Consumer<QuestProgress> end, List<ViewEvent> expected) {
            play.finishQuest(player, ERRAND);

            final List<ViewEvent> told = toldBy(() -> end.accept(errand()));

            assertThat(told).isEqualTo(expected);
            assertThat(stored()).isEqualTo(COMPLETED);
            verifyThePeltsWent(0);
        }

        @ParameterizedTest(name = "forgotten: {0}")
        @ValueSource(booleans = {true, false})
        void mayBegin_shouldHoldAfterTheEnd_whenTheQuestIsForgotten(boolean forgotten) {
            play.startQuest(player, ERRAND, 1);
            WorldLoopExtension.runInPass(() -> {
                if (forgotten) {
                    errand().finishRepeatable();
                } else {
                    errand().finish();
                }

                assertThat(errand().mayBegin()).isEqualTo(forgotten);
            });
        }

        @Test
        void finish_shouldLeaveNoStep_whenTheQuestStaysCompleted() {
            play.startQuest(player, ERRAND, 3);

            WorldLoopExtension.runInPass(() -> errand().finish());

            assertThat(play.stepOf(player, ERRAND)).isZero();
            leaveAndComeBack();
            assertThat(play.stepOf(player, ERRAND)).isZero();
        }

        @Test
        void finish_shouldBeStored_ofAQuestThatWasBegunForNow() {
            WorldLoopExtension.runInPass(() -> {
                errand().startForNow();
                errand().finish();
            });

            assertThat(stored()).isEqualTo(COMPLETED);
        }
    }

    /** The day of a daily quest begins at 6:30; the game begins on 2026-01-05 at 12:00. */
    @Nested
    class Daily {
        private QuestProgress daily() {
            return quests.byName(player, DAILY);
        }

        private boolean mayBegin() {
            return WorldLoopExtension.callInPass(() -> daily().mayBegin());
        }

        @ParameterizedTest(name = "{0} later")
        @CsvSource({
            "PT0S, 2026-01-06T06:30:00Z",
            "PT16H20S, 2026-01-06T06:30:00Z",
            "PT18H15M, 2026-01-06T06:30:00Z",
            "PT18H29M59S, 2026-01-06T06:30:00Z",
            "PT18H30M, 2026-01-07T06:30:00Z"
        })
        void finish_shouldStoreWhenTheQuestMayBeginAgain(Duration later, Instant expected) {
            play.startQuest(player, DAILY, 2);
            play.pass(later);

            WorldLoopExtension.runInPass(() -> daily().finish());

            assertThat(stored()).isEqualTo(Map.of("<state>", "Completed", "restartTime", "" + expected.toEpochMilli()));
        }

        @Test
        void finish_shouldCountTheDayAnew_whenTheQuestIsDone() {
            play.startQuest(player, DAILY, 2);
            WorldLoopExtension.runInPass(() -> daily().finish());
            play.pass(Duration.ofDays(1));

            WorldLoopExtension.runInPass(() -> daily().finish());

            assertThat(stored())
                    .isEqualTo(Map.of(
                            "<state>",
                            "Completed",
                            "restartTime",
                            "" + Instant.parse("2026-01-07T06:30:00Z").toEpochMilli()));
        }

        @Test
        void start_shouldBeginAgain_onTheNextDay_alsoOfOneWhoHasLeftTheGame() {
            play.startQuest(player, DAILY, 2);
            WorldLoopExtension.runInPass(() -> daily().finish());
            final String nextDay = stored().get("restartTime");
            leaveAndComeBack();

            play.pass(Duration.ofHours(18).plusMinutes(29));
            assertThat(mayBegin()).isFalse();
            play.pass(Duration.ofMinutes(1));
            assertThat(mayBegin()).isTrue();
            WorldLoopExtension.runInPass(() -> daily().start());

            assertThat(play.stepOf(player, DAILY)).isEqualTo(1);
            assertThat(stored()).isEqualTo(Map.of("<state>", "Started", "cond", "1", "restartTime", nextDay));
        }
    }

    @Nested
    class ComeBack {
        @Test
        void quest_shouldGoOn_withItsStepItsValuesAndTheStepsDone() {
            play.startQuest(player, ERRAND, 1);
            WorldLoopExtension.runInPass(() -> {
                errand().advanceQuietlyTo(4);
                errand().set(QuestCounter.named("kills"), 7);
            });
            final Map<String, String> before = stored();

            leaveAndComeBack();

            assertThat(stored())
                    .isEqualTo(before)
                    .isEqualTo(Map.of(
                            "<state>", "Started", "cond", "4", "kills", "7", "__compltdStateFlags", "" + 0x80000009));
            assertThat(play.stepOf(player, ERRAND)).isEqualTo(4);
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> errand().get(QuestCounter.named("kills"))))
                    .isEqualTo(7);
            assertThat(toldBy(() -> errand().advanceQuietlyTo(5))).containsExactly(logAt(5, 0x80000019), markedAt(5));
        }

        static Stream<Arguments> ways() {
            return Stream.of(
                    Arguments.of(
                            "start",
                            (Consumer<QuestProgress>) QuestProgress::start,
                            Map.of("<state>", "Started", "cond", "1"),
                            List.of(logAt(1), ACCEPTED)),
                    Arguments.of(
                            "startForNow",
                            (Consumer<QuestProgress>) QuestProgress::startForNow,
                            Map.of("cond", "1"),
                            List.of(logAt(1))));
        }

        /** Its step is stored without a stage. */
        @ParameterizedTest(name = "{0}")
        @MethodSource("ways")
        void questBegunForNow_shouldBeginOnceMore(
                String way, Consumer<QuestProgress> begin, Map<String, String> expectedRows, List<ViewEvent> expected) {
            WorldLoopExtension.runInPass(() -> errand().startForNow());

            leaveAndComeBack();

            assertThat(stored()).isEqualTo(Map.of("cond", "1"));
            assertThat(play.stepOf(player, ERRAND)).isZero();
            WorldLoopExtension.runInPass(() -> {
                assertThat(errand().isInTheLog()).isTrue();
                assertThat(errand().isStarted()).isFalse();
                assertThat(errand().mayBegin()).isTrue();
            });
            assertThat(toldBy(() -> begin.accept(errand())))
                    .as("the step is the one it had, so it is not marked")
                    .isEqualTo(expected);
            assertThat(stored()).isEqualTo(expectedRows);
            assertThat(play.stepOf(player, ERRAND)).isEqualTo(1);
        }

        @Test
        void valueThatIsNoNumber_shouldCountAsNone_andStayAsItIs() {
            final Map<String, String> rows = new HashMap<>(Map.of("<state>", "Started", "cond", "x", "kills", "many"));
            rows.put("note", null);

            enterWith(rows);

            assertThat(stored()).isEqualTo(rows);
            assertThat(play.stepOf(player, ERRAND)).isZero();
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> errand().get(QuestCounter.named("kills"))))
                    .isZero();
            assertThat(toldBy(() -> errand().advanceQuietlyTo(1))).containsExactly(logAt(1), markedAt(1));
        }
    }

    /** A quest of the log alone, begun without a word of the player. */
    @Nested
    class OfTheLog {
        private static final String QUEST = "Q00998_OfTheLog";
        private static final int NUMBER = 998;

        @BeforeEach
        void defineIt() {
            WorldLoopExtension.runInPass(() -> quests.defineForTheLog(QUEST, NUMBER));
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

        private void begins(String before, Consumer<QuestProgress> how, Map<String, String> expectedRows) {
            WorldLoopExtension.runInPass(() -> {
                comeTo(before);
                clearInvocations(player);

                how.accept(progress());

                assertThat(progress().isAtStep(1)).isTrue();
                assertThat(storedOf(player)).isEqualTo(expectedRows);
            });
            verify(player).tell(new QuestMarked(NUMBER, 1));
            verify(player, never()).tell(any(SoundPlayed.class));
        }

        @ParameterizedTest
        @ValueSource(strings = {"fresh", "completed"})
        void startUnasked_shouldBeginAndStoreIt_withoutASound(String before) {
            begins(before, QuestProgress::startUnasked, Map.of("<state>", "Started", "cond", "1"));
        }

        @Test
        void startForNow_shouldStoreTheStepAlone_ofAFreshQuest() {
            begins("fresh", QuestProgress::startForNow, Map.of("cond", "1"));
        }

        @Test
        void startForNow_shouldLeaveACompletedQuestCompleted_inWhatIsStored() {
            begins("completed", QuestProgress::startForNow, Map.of("<state>", "Completed", "cond", "1"));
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
        void isInTheLog_shouldHold_whileThePlayerHasAStateOfTheQuest(String before, boolean expected) {
            WorldLoopExtension.runInPass(() -> {
                comeTo(before);

                assertThat(progress().isInTheLog()).isEqualTo(expected);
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
}
