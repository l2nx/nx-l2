/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.lordship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ConfidantsTest {
    /**
     * @param underway what the chamberlain says to the confidant later on
     * @param host whom the confidant is sent to
     * @param toOthers what the host says to another member
     * @param refusal the answer of the host to a promise that does not count
     * @param laterStep the last one that needs the confidant again, {@code null} when none does
     * @param laterGreeting what the host says to the confidant then
     */
    @Builder(toBuilder = true)
    private record Errand(
            Supplier<LordPlay> castle,
            int chamberlain,
            int chooseStep,
            String question,
            String lordAbsent,
            String yes,
            String underway,
            int host,
            String greeting,
            String offer,
            String promise,
            String toOthers,
            String refusal,
            Integer laterStep,
            String laterGreeting) {
        @Override
        public String toString() {
            return "chamberlain " + chamberlain;
        }

        private LordPlay withTheFirstChosen() {
            final LordPlay play = castle.get();
            play.lordStandsAt(chooseStep);
            play.play.click(play.first, chamberlain, yes);
            return play;
        }
    }

    static Stream<Errand> errands() {
        return Stream.of(
                Errand.builder()
                        .castle(LordPlay::gludio)
                        .chamberlain(35100)
                        .chooseStep(2)
                        .question("35100-07.html")
                        .lordAbsent("35100-05a.html")
                        .yes("35100-08.html")
                        .underway("35100-08a.html")
                        .host(30298)
                        .greeting("30298-01.html")
                        .offer("30298-02.html")
                        .promise("30298-03.html")
                        .toOthers(LordPlay.NOTHING_HERE)
                        .refusal("30298-03a.html")
                        .laterStep(8)
                        .laterGreeting("30298-04a.html")
                        .build(),
                Errand.builder()
                        .castle(LordPlay::dion)
                        .chamberlain(35142)
                        .chooseStep(2)
                        .question("35142-05.html")
                        .lordAbsent("35142-05a.html")
                        .yes("35142-06.html")
                        .underway("35142-00a.html")
                        .host(31418)
                        .greeting("31418-01.html")
                        .offer("31418-02.html")
                        .promise("31418-03.html")
                        .toOthers(LordPlay.NOTHING_HERE)
                        .refusal("35142-05a.html")
                        .laterStep(8)
                        .laterGreeting("31418-04a.html")
                        .build(),
                Errand.builder()
                        .castle(LordPlay::innadril)
                        .chamberlain(35316)
                        .chooseStep(2)
                        .question("35316-07.html")
                        .lordAbsent("35316-07a.html")
                        .yes("35316-08.html")
                        .underway("35316-00b.html")
                        .host(30969)
                        .greeting("30969-01.html")
                        .offer("30969-02.html")
                        .promise("30969-03.html")
                        .toOthers("30969-00.html")
                        .refusal("30969-00a.html")
                        .build(),
                Errand.builder()
                        .castle(LordPlay::rune)
                        .chamberlain(35509)
                        .chooseStep(4)
                        .question("35509-07.html")
                        .lordAbsent("35509-07a.html")
                        .yes("35509-08.html")
                        .underway("35509-00b.html")
                        .host(31328)
                        .greeting("31328-01.html")
                        .offer("31328-02.html")
                        .promise("31328-03.html")
                        .toOthers("31328-00.html")
                        .refusal(LordPlay.NOTHING_HERE)
                        .laterStep(7)
                        .laterGreeting("31328-00a.html")
                        .build());
    }

    static Stream<Errand> errandsWithALaterStep() {
        return errands().filter(errand -> errand.laterStep() != null);
    }

    @ParameterizedTest
    @MethodSource("errands")
    void chosen_shouldActForTheLord_alsoAfterARestartGaveEverybodyAnotherHandle(Errand errand) {
        try (LordPlay castle = errand.castle().get()) {
            castle.lordStandsAt(errand.chooseStep());
            castle.play.talk(castle.first, errand.chamberlain());
            castle.play.click(castle.first, errand.chamberlain(), errand.yes());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 1);
            castle.swapHandlesOfTheMembers();

            castle.play.talk(castle.second, errand.host());
            castle.play.click(castle.second, errand.host(), errand.promise());
            castle.play.talk(castle.stranger, errand.host());
            castle.play.click(castle.stranger, errand.host(), errand.promise());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 1);
            castle.play.talk(castle.first, errand.host());
            castle.play.click(castle.first, errand.host(), errand.offer());
            castle.play.click(castle.first, errand.host(), errand.promise());
            castle.play.click(castle.first, errand.host(), errand.promise());
            castle.play.talk(castle.first, errand.chamberlain());

            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 2);
            assertThat(castle.play.pagesOf(castle.first))
                    .containsExactly(
                            errand.question(),
                            errand.yes(),
                            errand.greeting(),
                            errand.offer(),
                            errand.promise(),
                            errand.refusal(),
                            errand.underway());
            assertThat(castle.play.pagesOf(castle.second)).containsExactly(errand.toOthers(), errand.refusal());
            assertThat(castle.play.pagesOf(castle.stranger)).containsExactly(LordPlay.NOTHING_HERE, errand.refusal());
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void onlyOne_shouldBeChosen(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.play.click(castle.second, errand.chamberlain(), errand.yes());
            castle.play.talk(castle.second, errand.chamberlain());
            castle.play.talk(castle.first, errand.host());

            assertThat(castle.play.pagesOf(castle.second))
                    .containsExactly(errand.lordAbsent(), errand.chamberlain() + "-00a.html");
            assertThat(castle.play.pagesOf(castle.first)).endsWith(errand.greeting());
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void lord_shouldStandByTheChamberlain(Errand errand) {
        try (LordPlay castle = errand.castle().get()) {
            castle.lordStandsAt(errand.chooseStep());
            castle.play.talk(castle.first, castle.chamberlain(errand.chamberlain(), 201));
            castle.play.click(castle.first, castle.chamberlain(errand.chamberlain(), 201), errand.yes());
            assertThat(castle.step()).isEqualTo(errand.chooseStep());
            castle.play.talk(castle.first, castle.chamberlain(errand.chamberlain(), 200));
            castle.play.click(castle.first, castle.chamberlain(errand.chamberlain(), 200), errand.yes());

            assertThat(castle.play.pagesOf(castle.first))
                    .containsExactly(errand.lordAbsent(), errand.lordAbsent(), errand.question(), errand.yes());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 1);
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void confidant_shouldWaitForTheLordToComeBack(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.lordLeavesTheGame();
            castle.play.talk(castle.first, errand.chamberlain());
            castle.play.talk(castle.first, errand.host());
            castle.play.click(castle.first, errand.host(), errand.promise());
            castle.lordReturns();
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 1);
            castle.play.click(castle.first, errand.host(), errand.promise());

            assertThat(castle.play.pagesOf(castle.first))
                    .containsExactly(
                            errand.yes(),
                            errand.chamberlain() + "-00a.html",
                            LordPlay.NOTHING_HERE,
                            errand.refusal(),
                            errand.promise());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 2);
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void confidant_shouldDoNothing_whileTheCastleHasAnotherLord(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.castleGoesTo(mock(Clan.class));
            castle.play.talk(castle.first, errand.host());
            castle.play.click(castle.first, errand.host(), errand.promise());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 1);
            castle.castleComesBack();
            castle.play.talk(castle.first, errand.host());

            assertThat(castle.play.pagesOf(castle.first))
                    .containsExactly(errand.yes(), LordPlay.NOTHING_HERE, errand.refusal(), errand.greeting());
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void whoOnceHadTheQuestWithoutAStep_shouldGoOn(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.hasTheQuestWithoutAStep(castle.first);
            castle.play.talk(castle.first, errand.host());
            assertThat(castle.play.pagesOf(castle.first)).endsWith(errand.greeting());

            castle.lordStandsAt(errand.chooseStep());
            castle.hasTheQuestWithoutAStep(castle.second);
            castle.play.talk(castle.second, errand.chamberlain());
            castle.play.talk(castle.second, errand.chamberlain());
            assertThat(castle.play.pagesOf(castle.second)).containsExactly(errand.question(), errand.question());
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void whoHasBegunTheQuest_shouldActForTheLord(Errand errand) {
        try (LordPlay castle = errand.castle().get()) {
            castle.lordStandsAt(errand.chooseStep());
            castle.hasBegunTheQuest(castle.first, 1);

            castle.play.talk(castle.first, errand.chamberlain());
            castle.play.click(castle.first, errand.chamberlain(), errand.yes());
            castle.play.talk(castle.first, errand.host());
            castle.play.click(castle.first, errand.host(), errand.offer());
            castle.play.click(castle.first, errand.host(), errand.promise());

            assertThat(castle.play.pagesOf(castle.first))
                    .containsExactly(
                            errand.question(), errand.yes(), errand.greeting(), errand.offer(), errand.promise());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 2);
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void lordWhoWaitsForNobody_shouldChooseAgain(Errand errand) {
        try (LordPlay castle = errand.castle().get()) {
            castle.lordStandsAt(errand.chooseStep() + 1);
            castle.play.talk(castle.first, errand.chamberlain());
            castle.play.click(castle.first, errand.chamberlain(), errand.yes());
            castle.play.talk(castle.first, errand.host());

            assertThat(castle.play.pagesOf(castle.first))
                    .containsExactly(errand.question(), errand.yes(), errand.greeting());
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void whoHasLeftTheClan_shouldBeReplaced(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.leavesTheClan(castle.first);

            castle.play.talk(castle.second, errand.chamberlain());
            castle.play.click(castle.second, errand.chamberlain(), errand.yes());
            castle.play.talk(castle.second, errand.host());

            assertThat(castle.play.pagesOf(castle.second))
                    .containsExactly(errand.question(), errand.yes(), errand.greeting());
            assertThat(castle.step()).isEqualTo(errand.chooseStep() + 1);
        }
    }

    @ParameterizedTest
    @MethodSource("errandsWithALaterStep")
    void whoHasLeftTheClanLater_shouldBeReplaced_andTheLordStaysAtTheirStep(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.lordStandsAtWithTheConfidant(errand.laterStep());
            castle.leavesTheClan(castle.first);

            castle.play.talk(castle.second, errand.chamberlain());
            castle.play.click(castle.second, errand.chamberlain(), errand.yes());
            castle.play.talk(castle.second, errand.host());

            assertThat(castle.play.pagesOf(castle.second))
                    .containsExactly(errand.question(), errand.yes(), errand.laterGreeting());
            assertThat(castle.step()).isEqualTo(errand.laterStep());
        }
    }

    @Test
    void pagansOfWhoHasLeftTheClan_shouldStillCount() {
        try (LordPlay castle = LordPlay.rune()) {
            castle.lordStandsAt(4);
            castle.play.click(castle.first, 35509, "35509-08.html");
            castle.lordStandsAtWithTheConfidant(7);
            castle.kill(castle.first, 22138, 99);
            castle.leavesTheClan(castle.first);

            castle.play.click(castle.second, 35509, "35509-08.html");
            castle.play.talk(castle.lord, 31348);
            castle.kill(castle.second, 22138, 1);
            castle.play.talk(castle.lord, 31348);

            assertThat(castle.play.pagesOf(castle.lord)).containsExactly("31348-04.html", "31348-07.html");
        }
    }

    @ParameterizedTest
    @MethodSource("errands")
    void whoIsNotInTheGame_shouldStayTheConfidant(Errand errand) {
        try (LordPlay castle = errand.withTheFirstChosen()) {
            castle.leavesTheGame(castle.first);

            castle.play.talk(castle.second, errand.chamberlain());
            castle.play.click(castle.second, errand.chamberlain(), errand.yes());

            assertThat(castle.play.pagesOf(castle.second))
                    .containsExactly(errand.chamberlain() + "-00a.html", errand.lordAbsent());
        }
    }
}
