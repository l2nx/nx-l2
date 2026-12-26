/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00709_PathToBecomingALordDion;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00709_PathToBecomingALordDionTest {
    private static final int CROSBY = 35142;
    private static final int ROUKE = 31418;
    private static final int SOPHYA = 30735;
    private static final int OL_MAHUM = 20208;
    private static final int MANDRAGORA = 20154;
    private static final int ROOT = 13849;

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.dion();
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep() {
        castle.play.click(castle.lord, CROSBY, "35142-02.html");
        castle.play.click(castle.lord, CROSBY, "35142-03.html");
        castle.play.talk(castle.lord, CROSBY);
        castle.play.talk(castle.lord, CROSBY);
        castle.play.click(castle.first, CROSBY, "35142-06.html");
        castle.play.talk(castle.lord, CROSBY);
        castle.play.click(castle.first, ROUKE, "31418-03.html");
        castle.play.talk(castle.lord, CROSBY);
        castle.play.talk(castle.lord, CROSBY);
        assertThat(castle.step()).isEqualTo(5);

        castle.play.talk(castle.lord, SOPHYA);
        castle.play.click(castle.lord, SOPHYA, "30735-02.html");
        castle.play.talk(castle.lord, CROSBY);
        castle.play.kill(castle.lord, OL_MAHUM);
        castle.play.kill(castle.lord, castle.spawned.getFirst());
        castle.play.talk(castle.lord, CROSBY);
        castle.play.click(castle.lord, SOPHYA, "30735-05.html");
        castle.play.talk(castle.lord, SOPHYA);
        castle.play.talk(castle.lord, CROSBY);

        assertThat(castle.step()).isEqualTo(8);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35142-02.html",
                        "35142-03.html",
                        "35142-04.html",
                        "35142-04a.html",
                        "35142-08.html",
                        "35142-07.html",
                        "35142-07.html",
                        "30735-01.html",
                        "30735-02.html",
                        "35142-08.html",
                        "35142-08.html",
                        "30735-05.html",
                        "30735-06.html",
                        "35142-08.html");
    }

    @ParameterizedTest(name = "the lord at step {0}")
    @ValueSource(ints = {4, 5, 6, 7, 8})
    void roots_shouldBeFoundByTheConfidantAlone(int step) {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(step);

        castle.kill(castle.lord, MANDRAGORA, 1);
        castle.kill(castle.second, MANDRAGORA, 1);
        castle.kill(castle.stranger, MANDRAGORA, 1);
        assertThat(castle.bag.content()).isEmpty();
        castle.kill(castle.first, MANDRAGORA, 1);
        castle.kill(castle.first, 20155, 1);
        castle.kill(castle.first, 20156, 1);

        assertThat(castle.bag.content()).isEqualTo(Map.of(ROOT, 3L));
        assertThat(castle.bag.chanceOf(ROOT)).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "the lord at step {0}")
    @ValueSource(ints = {3, 9})
    void roots_shouldNotBeFound_whileNobodyWaitsForThem(int step) {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(step);

        castle.kill(castle.first, MANDRAGORA, 1);

        assertThat(castle.bag.content()).isEmpty();
    }

    @Test
    void hundredRoots_shouldBeDeliveredOnce() {
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(8);
        castle.kill(castle.first, MANDRAGORA, 99);
        castle.play.talk(castle.first, ROUKE);
        castle.play.click(castle.first, ROUKE, "31418-05.html");
        assertThat(castle.bag.content()).isEqualTo(Map.of(ROOT, 99L));
        assertThat(castle.step()).isEqualTo(8);

        castle.kill(castle.first, MANDRAGORA, 2);
        assertThat(castle.bag.content()).isEqualTo(Map.of(ROOT, 100L));
        castle.play.talk(castle.first, ROUKE);
        castle.play.click(castle.first, ROUKE, "31418-05.html");
        castle.play.click(castle.first, ROUKE, "31418-05.html");
        castle.play.talk(castle.first, ROUKE);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(9);
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly(
                        "35142-06.html",
                        "31418-04a.html",
                        "31418-04a.html",
                        "31418-04.html",
                        "31418-05.html",
                        "35142-05a.html",
                        "31418-06.html");
    }

    @Test
    void roots_shouldComeFromAConfidant_whoHasBegunTheQuest() {
        castle.hasBegunTheQuest(castle.first, 1);
        chooseTheFirst();
        castle.lordStandsAtWithTheConfidant(8);
        castle.kill(castle.first, MANDRAGORA, 100);

        castle.play.talk(castle.first, ROUKE);
        castle.play.click(castle.first, ROUKE, "31418-05.html");
        castle.play.talk(castle.first, ROUKE);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(9);
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly("35142-06.html", "31418-04.html", "31418-05.html", "31418-06.html");
    }

    private void chooseTheFirst() {
        castle.lordStandsAt(2);
        castle.play.click(castle.first, CROSBY, "35142-06.html");
    }
}
