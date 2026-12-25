/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00715_PathToBecomingALordGoddard;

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
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00715_PathToBecomingALordGoddardTest {
    private static final int ALFRED = 35363;
    private static final int ASHUTAR = 25316;
    private static final int NASTRON = 25306;

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.goddard();
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @ParameterizedTest(name = "the choice {0}")
    @CsvSource({
        "35363-04a.html, 35363-05a.html, 25316, 35363-06a.html, 25306, 8",
        "35363-04b.html, 35363-05b.html, 25306, 35363-06b.html, 25316, 9"
    })
    void bothSpirits_shouldFall_inTheOrderTheLordChooses(
            String choice, String waiting, int first, String half, int second, int last) {
        castle.play.click(castle.lord, ALFRED, "35363-02.html");
        castle.play.click(castle.lord, ALFRED, "35363-03.html");
        castle.play.talk(castle.lord, ALFRED);
        castle.play.click(castle.lord, ALFRED, choice);
        castle.kill(castle.lord, second, 1);
        castle.play.talk(castle.lord, ALFRED);
        castle.kill(castle.lord, first, 1);
        castle.kill(castle.lord, second, 1);
        castle.play.talk(castle.lord, ALFRED);
        castle.kill(castle.lord, first, 1);
        castle.play.talk(castle.lord, ALFRED);
        castle.kill(castle.lord, second, 1);
        castle.play.talk(castle.lord, ALFRED);

        assertThat(castle.step()).isEqualTo(last);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35363-02.html",
                        "35363-03.html",
                        "35363-03.html",
                        choice,
                        waiting,
                        half,
                        half,
                        "35363-07.html");
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"2, 25306, 4", "3, 25316, 5", "6, 25316, 9", "7, 25306, 8"})
    void spirit_shouldAlsoFallByAMemberOfTheClan(int step, int spirit, int next) {
        castle.lordStandsAt(step);
        castle.kill(castle.stranger, spirit, 1);
        castle.kill(castle.first, spirit == NASTRON ? ASHUTAR : NASTRON, 1);
        castle.lordLeavesTheGame();
        castle.kill(castle.first, spirit, 1);
        castle.lordReturns();
        assertThat(castle.step()).isEqualTo(step);

        castle.kill(castle.first, spirit, 1);

        assertThat(castle.step()).isEqualTo(next);
    }

    @Test
    void spirit_shouldFallForTheLord_alsoByOneWhoOnceWasLord() {
        castle.lordStandsAt(2);
        castle.play.startQuest(castle.first, "Q00715_PathToBecomingALordGoddard", 2);

        castle.kill(castle.first, NASTRON, 1);

        assertThat(castle.step()).isEqualTo(4);
        assertThat(castle.play.stepOf(castle.first, "Q00715_PathToBecomingALordGoddard"))
                .isEqualTo(2);
    }

    @Test
    void crown_shouldAlsoWaitAfterNastron() {
        castle.lordStandsAt(8);

        castle.play.talk(castle.lord, ALFRED);
        castle.play.click(castle.lord, ALFRED, "35363-08.html");
        castle.play.talk(castle.lord, ALFRED);

        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("35363-07.html", "35363-08.html", "35363-01.html");
    }
}
