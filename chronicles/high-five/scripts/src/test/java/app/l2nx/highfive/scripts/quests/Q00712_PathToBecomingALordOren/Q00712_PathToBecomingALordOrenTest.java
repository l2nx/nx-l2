/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00712_PathToBecomingALordOren;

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
class Q00712_PathToBecomingALordOrenTest {
    private static final int BRASSEUR = 35226;
    private static final int CROOP = 30676;
    private static final int MARTY = 30169;
    private static final int VALLERIA = 30176;
    private static final int ORB = 13851;

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.oren();
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep_whileTwoMembersAskForThem() {
        castle.play.click(castle.lord, BRASSEUR, "35226-02.html");
        castle.play.click(castle.lord, BRASSEUR, "35226-03.html");
        castle.play.talk(castle.lord, BRASSEUR);
        castle.play.talk(castle.lord, BRASSEUR);
        castle.play.talk(castle.lord, CROOP);
        castle.play.click(castle.lord, CROOP, "30676-02.html");
        castle.play.click(castle.lord, CROOP, "30676-03.html");
        castle.play.talk(castle.lord, CROOP);

        castle.play.talk(castle.first, MARTY);
        castle.play.click(castle.first, MARTY, "30169-02.html");
        castle.play.click(castle.first, MARTY, "30169-02.html");
        castle.play.talk(castle.first, MARTY);
        assertThat(castle.step()).isEqualTo(4);
        castle.play.talk(castle.lord, CROOP);
        castle.play.talk(castle.second, VALLERIA);
        castle.play.click(castle.second, VALLERIA, "30176-02.html");
        castle.play.click(castle.second, VALLERIA, "30176-02.html");
        castle.play.talk(castle.second, VALLERIA);
        castle.play.talk(castle.second, MARTY);

        castle.play.talk(castle.lord, CROOP);
        castle.play.click(castle.lord, CROOP, "30676-05.html");
        castle.play.talk(castle.lord, CROOP);

        assertThat(castle.step()).isEqualTo(6);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35226-02.html",
                        "35226-03.html",
                        "35226-04.html",
                        "35226-04.html",
                        "30676-01.html",
                        "30676-02.html",
                        "30676-03.html",
                        "30676-03.html",
                        "30676-03.html",
                        "30676-04.html",
                        "30676-05.html",
                        "30676-05.html");
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly("30169-01.html", "30169-02.html", LordPlay.NOTHING_HERE, "30169-00.html");
        assertThat(castle.play.pagesOf(castle.second))
                .containsExactly(
                        "30176-01.html",
                        "30176-02.html",
                        LordPlay.NOTHING_HERE,
                        LordPlay.NOTHING_HERE,
                        LordPlay.NOTHING_HERE);
    }

    @Test
    void ivoryTower_shouldAnswerMembers_whoHaveBegunTheQuest() {
        castle.lordStandsAt(3);
        castle.hasBegunTheQuest(castle.first, 1);
        castle.hasBegunTheQuest(castle.second, 1);

        castle.play.talk(castle.first, MARTY);
        castle.play.click(castle.first, MARTY, "30169-02.html");
        castle.play.talk(castle.second, VALLERIA);
        castle.play.click(castle.second, VALLERIA, "30176-02.html");

        assertThat(castle.step()).isEqualTo(5);
        assertThat(castle.play.pagesOf(castle.first)).containsExactly("30169-01.html", "30169-02.html");
        assertThat(castle.play.pagesOf(castle.second)).containsExactly("30176-01.html", "30176-02.html");
    }

    @Test
    void ivoryTower_shouldHaveNothing_forAStrangerOrWithoutTheLord() {
        castle.lordStandsAt(3);
        castle.play.talk(castle.stranger, MARTY);
        castle.play.click(castle.stranger, MARTY, "30169-02.html");
        castle.lordLeavesTheGame();
        castle.play.talk(castle.first, MARTY);
        castle.play.click(castle.first, MARTY, "30169-02.html");
        castle.lordReturns();

        assertThat(castle.step()).isEqualTo(3);
        assertThat(castle.play.pagesOf(castle.stranger)).containsExactly(LordPlay.NOTHING_HERE, LordPlay.NOTHING_HERE);
        assertThat(castle.play.pagesOf(castle.first)).containsExactly(LordPlay.NOTHING_HERE, LordPlay.NOTHING_HERE);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20575, 20576})
    void threeHundredOrbs_shouldBeBrought_alsoWhenSomeWereLost(int monster) {
        castle.lordStandsAt(6);
        castle.together(castle.first, castle.lord);
        castle.kill(castle.first, monster, 1);
        castle.kill(castle.lord, monster, 299);
        assertThat(castle.step()).isEqualTo(6);
        castle.kill(castle.lord, monster, 1);
        assertThat(castle.step()).isEqualTo(7);

        castle.bag.take(castle.lord, ORB, 1);
        castle.play.talk(castle.lord, CROOP);
        castle.play.click(castle.lord, CROOP, "30676-07.html");
        assertThat(castle.bag.content()).isEqualTo(Map.of(ORB, 299L));
        castle.kill(castle.lord, monster, 2);
        castle.play.talk(castle.lord, CROOP);
        castle.play.click(castle.lord, CROOP, "30676-07.html");
        castle.play.click(castle.lord, CROOP, "30676-07.html");
        castle.play.talk(castle.lord, CROOP);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(8);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly("30676-05.html", "30676-05.html", "30676-06.html", "30676-07.html", "30676-08.html");
    }
}
