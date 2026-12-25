/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00714_PathToBecomingALordSchuttgart;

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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00714_PathToBecomingALordSchuttgartTest {
    private static final int AUGUST = 35555;
    private static final int NEWYEAR = 31961;
    private static final int YASHENI = 31958;
    private static final int GUARD_GOLEM = 22809;
    private static final int SHARD = 17162;

    private static final String OLD_MANAGER = "Q00114_ResurrectionOfAnOldManager";
    private static final String LAST_RESEARCH = "Q00120_PavelsLastResearch";
    private static final String PAVEL_THE_GIANT = "Q00121_PavelTheGiant";

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.schuttgart();
        castle.knowQuest(114, OLD_MANAGER);
        castle.knowQuest(120, LAST_RESEARCH);
        castle.knowQuest(121, PAVEL_THE_GIANT);
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep() {
        castle.play.click(castle.lord, AUGUST, "35555-02.html");
        castle.play.click(castle.lord, AUGUST, "35555-03.html");
        castle.play.talk(castle.lord, AUGUST);
        castle.play.click(castle.lord, AUGUST, "35555-05.html");
        castle.play.talk(castle.lord, AUGUST);
        castle.play.talk(castle.lord, NEWYEAR);
        castle.play.click(castle.lord, NEWYEAR, "31961-02.html");
        castle.play.click(castle.lord, NEWYEAR, "31961-03.html");
        castle.play.finishQuest(castle.lord, OLD_MANAGER);
        castle.play.finishQuest(castle.lord, LAST_RESEARCH);
        castle.play.finishQuest(castle.lord, PAVEL_THE_GIANT);
        castle.play.talk(castle.lord, NEWYEAR);
        castle.play.talk(castle.lord, YASHENI);
        castle.play.click(castle.lord, YASHENI, "31958-02.html");
        castle.play.talk(castle.lord, YASHENI);

        assertThat(castle.step()).isEqualTo(5);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35555-02.html",
                        "35555-03.html",
                        "35555-04.html",
                        "35555-05.html",
                        "35555-06.html",
                        "31961-01.html",
                        "31961-02.html",
                        "31961-03.html",
                        "31961-04.html",
                        "31958-01.html",
                        "31958-02.html",
                        "31958-03.html");
    }

    @ParameterizedTest(name = "without {0}")
    @CsvSource({
        "Q00114_ResurrectionOfAnOldManager, 31961-04b.html",
        "Q00120_PavelsLastResearch, 31961-04a.html",
        "Q00121_PavelTheGiant, 31961-04c.html"
    })
    void newyear_shouldAskForEachOfTheThreeQuests(String missing, String page) {
        castle.lordStandsAt(3);
        for (String quest : new String[] {OLD_MANAGER, LAST_RESEARCH, PAVEL_THE_GIANT}) {
            if (quest.equals(missing)) {
                castle.play.startQuest(castle.lord, quest, 1);
            } else {
                castle.play.finishQuest(castle.lord, quest);
            }
        }

        castle.play.talk(castle.lord, NEWYEAR);
        assertThat(castle.step()).isEqualTo(3);
        castle.play.finishQuest(castle.lord, missing);
        castle.play.talk(castle.lord, NEWYEAR);

        assertThat(castle.step()).isEqualTo(4);
        assertThat(castle.play.pagesOf(castle.lord)).containsExactly(page, "31961-04.html");
    }

    @ParameterizedTest(name = "the golem {0}")
    @ValueSource(ints = {22801, 22802, 22803, 22804, 22805, 22806, 22807, 22808, 22809, 22810, 22811})
    void golem_shouldLeaveAShard_toTheLordWhoKillsIt(int golem) {
        castle.lordStandsAt(5);
        castle.together(castle.first, castle.lord);
        castle.kill(castle.first, golem, 1);
        assertThat(castle.bag.content()).isEmpty();

        castle.kill(castle.lord, golem, 1);

        assertThat(castle.bag.content()).isEqualTo(Map.of(SHARD, 1L));
    }

    @Test
    void threeHundredShards_shouldBeBrought_alsoWhenSomeWereLost() {
        castle.lordStandsAt(5);
        castle.kill(castle.lord, GUARD_GOLEM, 299);
        assertThat(castle.step()).isEqualTo(5);
        castle.kill(castle.lord, GUARD_GOLEM, 1);
        assertThat(castle.step()).isEqualTo(6);

        castle.bag.take(castle.lord, SHARD, 1);
        castle.play.talk(castle.lord, YASHENI);
        assertThat(castle.bag.content()).isEqualTo(Map.of(SHARD, 299L));
        castle.kill(castle.lord, GUARD_GOLEM, 2);
        castle.play.talk(castle.lord, YASHENI);
        castle.play.talk(castle.lord, YASHENI);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(7);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly("31958-03.html", "31958-04.html", LordPlay.NOTHING_HERE);
    }
}
