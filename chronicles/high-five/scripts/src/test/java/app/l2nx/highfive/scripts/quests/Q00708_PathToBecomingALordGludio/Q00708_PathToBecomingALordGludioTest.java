/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00708_PathToBecomingALordGludio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.lordship.LordPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00708_PathToBecomingALordGludioTest {
    private static final int SAYRES = 35100;
    private static final int PINTER = 30298;
    private static final int BATHIS = 30332;
    private static final int SKELETON = 20045;

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.gludio();
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep() {
        castle.play.talk(castle.lord, SAYRES);
        castle.play.click(castle.lord, SAYRES, "35100-02.html");
        castle.play.click(castle.lord, SAYRES, "35100-03.html");
        castle.play.talk(castle.lord, SAYRES);
        castle.play.click(castle.lord, SAYRES, "35100-05.html");
        castle.play.talk(castle.lord, SAYRES);
        assertThat(castle.step()).isEqualTo(2);

        castle.play.click(castle.first, SAYRES, "35100-08.html");
        castle.play.talk(castle.lord, SAYRES);
        castle.play.click(castle.first, PINTER, "30298-03.html");
        castle.play.talk(castle.lord, SAYRES);
        castle.play.talk(castle.lord, SAYRES);
        assertThat(castle.step()).isEqualTo(5);

        castle.play.talk(castle.lord, BATHIS);
        castle.play.click(castle.lord, BATHIS, "30332-02.html");
        castle.play.talk(castle.lord, SAYRES);
        assertThat(castle.step()).isEqualTo(6);
        castle.play.kill(castle.lord, SKELETON);
        castle.play.kill(castle.lord, castle.spawned.getFirst());
        castle.play.talk(castle.lord, SAYRES);
        castle.play.click(castle.lord, BATHIS, "30332-05.html");
        castle.play.talk(castle.lord, SAYRES);
        assertThat(castle.step()).isEqualTo(8);

        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35100-01.html",
                        "35100-02.html",
                        "35100-03.html",
                        "35100-04.html",
                        "35100-05.html",
                        "35100-06.html",
                        LordPlay.NOTHING_HERE,
                        "35100-09.html",
                        "35100-10.html",
                        "30332-01.html",
                        "30332-02.html",
                        "35100-10.html",
                        "35100-10.html",
                        "30332-05.html",
                        "35100-09.html");
        verify(castle.speech)
                .shout(
                        any(),
                        eq(
                                NpcStringId
                                        .LISTEN_YOU_VILLAGERS_OUR_LIEGE_WHO_WILL_SOON_BECOME_A_LORD_HAS_DEFEATED_THE_HEADLESS_KNIGHT_YOU_CAN_NOW_REST_EASY));
    }

    @ParameterizedTest(name = "one of the item {0} is missing")
    @CsvSource({"1867", "1865", "1869", "1879"})
    void supplies_shouldBeTakenTogetherOrNotAtAll(int missing) {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(8);
        castle.bag.with(1867, 100).with(1865, 100).with(1869, 100).with(1879, 50);
        castle.bag.take(castle.first, missing, 1);
        final Map<Integer, Long> before = castle.bag.content();

        castle.play.talk(castle.first, PINTER);
        castle.play.click(castle.first, PINTER, "30298-05.html");
        assertThat(castle.bag.content()).isEqualTo(before);
        assertThat(castle.step()).isEqualTo(8);

        castle.bag.with(missing, 1);
        castle.play.talk(castle.first, PINTER);
        castle.play.click(castle.first, PINTER, "30298-05.html");
        castle.play.click(castle.first, PINTER, "30298-05.html");
        castle.play.talk(castle.first, PINTER);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(9);
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly(
                        "35100-08.html",
                        "30298-04a.html",
                        "30298-04a.html",
                        "30298-04.html",
                        "30298-05.html",
                        "30298-03a.html",
                        "30298-06.html");
    }

    @Test
    void supplies_shouldComeFromTheConfidant_whileTheLordIsInTheGame() {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(8);
        castle.bag.with(1867, 100).with(1865, 100).with(1869, 100).with(1879, 50);
        final Map<Integer, Long> before = castle.bag.content();

        castle.play.talk(castle.second, PINTER);
        castle.play.click(castle.second, PINTER, "30298-05.html");
        castle.lordLeavesTheGame();
        castle.play.click(castle.first, PINTER, "30298-05.html");
        castle.lordReturns();

        assertThat(castle.bag.content()).isEqualTo(before);
        assertThat(castle.step()).isEqualTo(8);
        assertThat(castle.play.pagesOf(castle.second)).containsExactly(LordPlay.NOTHING_HERE, "30298-03a.html");
        assertThat(castle.play.pagesOf(castle.first)).containsExactly("35100-08.html", "30298-03a.html");
    }

    @Test
    void supplies_shouldComeFromAConfidant_whoHasBegunTheQuest() {
        castle.hasBegunTheQuest(castle.first, 1);
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(8);
        castle.bag.with(1867, 100).with(1865, 100).with(1869, 100).with(1879, 50);

        castle.play.talk(castle.first, PINTER);
        castle.play.click(castle.first, PINTER, "30298-05.html");
        castle.play.talk(castle.first, PINTER);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(9);
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly("35100-08.html", "30298-04.html", "30298-05.html", "30298-06.html");
    }

    private void chooseTheFirst() {
        castle.lordStandsAt(2);
        castle.play.click(castle.first, SAYRES, "35100-08.html");
    }
}
