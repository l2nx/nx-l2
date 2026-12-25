/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00716_PathToBecomingALordRune;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.lordship.LordPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00716_PathToBecomingALordRuneTest {
    private static final int FREDERICK = 35509;
    private static final int AGRIPEL = 31348;
    private static final int INNOCENTIN = 31328;
    private static final int PAGAN = 22138;

    private static final String HIDDEN_TRUTH = "Q00021_HiddenTruth";
    private static final String BEHIND_THE_TRUTH = "Q00025_HidingBehindTheTruth";

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.rune();
        castle.knowQuest(21, HIDDEN_TRUTH);
        castle.knowQuest(25, BEHIND_THE_TRUTH);
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep() {
        castle.play.click(castle.lord, FREDERICK, "35509-02.html");
        castle.play.click(castle.lord, FREDERICK, "35509-03.html");
        castle.play.finishQuest(castle.lord, HIDDEN_TRUTH);
        castle.play.finishQuest(castle.lord, BEHIND_THE_TRUTH);
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.talk(castle.lord, AGRIPEL);
        castle.play.click(castle.lord, AGRIPEL, "31348-02.html");
        castle.play.click(castle.lord, AGRIPEL, "31348-03.html");
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.click(castle.first, FREDERICK, "35509-08.html");
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.click(castle.first, INNOCENTIN, "31328-03.html");
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.talk(castle.lord, FREDERICK);
        castle.play.talk(castle.first, INNOCENTIN);

        assertThat(castle.step()).isEqualTo(7);
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly("35509-08.html", "31328-03.html", "31328-00a.html");
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35509-02.html",
                        "35509-03.html",
                        "35509-04.html",
                        "35509-04a.html",
                        "31348-01.html",
                        "31348-02.html",
                        "31348-03.html",
                        "35509-05.html",
                        "35509-06.html",
                        "35509-09.html",
                        "35509-10.html",
                        "35509-11.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(strings = {HIDDEN_TRUTH, BEHIND_THE_TRUTH})
    void frederick_shouldAskForBothQuests(String missing) {
        castle.lordStandsAt(1);
        castle.play.finishQuest(castle.lord, missing.equals(HIDDEN_TRUTH) ? BEHIND_THE_TRUTH : HIDDEN_TRUTH);
        castle.play.startQuest(castle.lord, missing, 1);

        castle.play.talk(castle.lord, FREDERICK);
        assertThat(castle.step()).isEqualTo(1);
        castle.play.finishQuest(castle.lord, missing);
        castle.play.talk(castle.lord, FREDERICK);

        assertThat(castle.step()).isEqualTo(2);
        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("35509-03.html", "35509-04.html");
    }

    @Test
    void agripel_shouldGiveIn_whenTheConfidantHasBeatenHundredPagans() {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(7);
        castle.kill(castle.first, PAGAN, 99);
        castle.kill(castle.lord, PAGAN, 1);
        castle.kill(castle.second, PAGAN, 1);
        castle.kill(castle.stranger, PAGAN, 1);
        castle.lordLeavesTheGame();
        castle.kill(castle.first, PAGAN, 1);
        castle.lordReturns();
        castle.play.talk(castle.lord, AGRIPEL);
        castle.play.click(castle.lord, AGRIPEL, "31348-05.html");
        castle.play.click(castle.lord, AGRIPEL, "31348-06.html");
        castle.play.click(castle.lord, AGRIPEL, "31348-08.html");
        assertThat(castle.step()).isEqualTo(7);

        castle.kill(castle.first, PAGAN, 1);
        castle.play.talk(castle.lord, AGRIPEL);
        castle.play.click(castle.lord, AGRIPEL, "31348-08.html");
        castle.play.talk(castle.lord, AGRIPEL);

        assertThat(castle.step()).isEqualTo(8);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "31348-04.html",
                        "31348-05.html",
                        "31348-06.html",
                        LordPlay.NOTHING_HERE,
                        "31348-07.html",
                        "31348-08.html",
                        "31348-09.html");
    }

    @Test
    void pagans_shouldNotCount_beforeTheLordNegotiatesAgain() {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(6);
        castle.kill(castle.first, PAGAN, 1);
        castle.lordStandsAtWithTheConfidant(7);
        castle.kill(castle.first, PAGAN, 99);

        castle.play.talk(castle.lord, AGRIPEL);

        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("31348-04.html");
    }

    @ParameterizedTest(name = "the pagan {0}")
    @ValueSource(ints = {22138, 22176, 22188, 22195})
    void everyKind_shouldCount(int pagan) {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(7);

        castle.kill(castle.first, pagan, 100);
        castle.play.talk(castle.lord, AGRIPEL);

        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("31348-07.html");
    }

    private void chooseTheFirst() {
        castle.lordStandsAt(4);
        castle.play.click(castle.first, FREDERICK, "35509-08.html");
    }
}
