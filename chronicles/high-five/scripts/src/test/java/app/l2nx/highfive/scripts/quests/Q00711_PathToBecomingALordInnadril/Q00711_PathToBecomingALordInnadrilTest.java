/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00711_PathToBecomingALordInnadril;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.lordship.LordPlay;
import java.util.stream.IntStream;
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
class Q00711_PathToBecomingALordInnadrilTest {
    private static final int NEURATH = 35316;
    private static final int IASON_HEINE = 30969;
    private static final int CROKIAN = 20789;

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.innadril();
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep() {
        castle.play.click(castle.lord, NEURATH, "35316-02.html");
        castle.play.click(castle.lord, NEURATH, "35316-03.html");
        castle.play.talk(castle.lord, NEURATH);
        castle.play.click(castle.lord, NEURATH, "35316-05.html");
        castle.play.talk(castle.lord, NEURATH);
        castle.play.click(castle.first, NEURATH, "35316-08.html");
        castle.play.talk(castle.lord, NEURATH);
        castle.play.click(castle.first, IASON_HEINE, "30969-03.html");
        castle.play.talk(castle.first, IASON_HEINE);
        castle.play.talk(castle.second, IASON_HEINE);
        castle.play.talk(castle.lord, NEURATH);
        castle.play.talk(castle.lord, NEURATH);
        castle.play.talk(castle.first, IASON_HEINE);
        castle.play.talk(castle.second, IASON_HEINE);

        assertThat(castle.step()).isEqualTo(5);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35316-02.html",
                        "35316-03.html",
                        "35316-04.html",
                        "35316-05.html",
                        "35316-06.html",
                        "35316-09.html",
                        "35316-10.html",
                        "35316-10.html");
        assertThat(castle.play.pagesOf(castle.first))
                .containsExactly("35316-08.html", "30969-03.html", "30969-03.html", "30969-00a.html");
        assertThat(castle.play.pagesOf(castle.second)).containsExactly("30969-00.html", LordPlay.NOTHING_HERE);
    }

    private void returnFreight(Player... followers) {
        WorldLoopExtension.runInPass(() -> {
            for (Player follower : followers) {
                Q00711_PathToBecomingALordInnadril.countFollower(castle.quests, follower);
            }
        });
    }

    private Player[] members(int howMany) {
        return IntStream.range(21, 21 + howMany).mapToObj(castle::member).toArray(Player[]::new);
    }

    @Test
    void hundredAlligators_shouldBeEnough_whenTheFreightIsFound() {
        castle.lordStandsAt(5);
        returnFreight(members(10));
        castle.together(castle.first, castle.lord);
        castle.kill(castle.first, CROKIAN, 1);
        castle.kill(castle.lord, CROKIAN, 99);
        assertThat(castle.step()).isEqualTo(5);

        castle.kill(castle.lord, CROKIAN, 1);

        assertThat(castle.step()).isEqualTo(6);
    }

    @Test
    void lord_shouldWaitForTheFreight_whenTheAlligatorsAreGoneFirst() {
        castle.lordStandsAt(4);
        returnFreight(castle.first);
        castle.play.talk(castle.lord, NEURATH);
        castle.kill(castle.lord, CROKIAN, 100);
        assertThat(castle.step()).isEqualTo(7);

        returnFreight(castle.first, castle.stranger);
        returnFreight(members(8));
        castle.play.talk(castle.lord, NEURATH);
        assertThat(castle.step()).isEqualTo(7);
        returnFreight(castle.second);
        castle.play.talk(castle.lord, NEURATH);

        assertThat(castle.step()).isEqualTo(6);
        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("35316-10.html", "35316-10.html", "35316-11.html");
    }

    @ParameterizedTest(name = "the lord at step {0}")
    @ValueSource(ints = {1, 2, 3})
    void freight_shouldNotCount_beforeHeineHasAskedForIt(int step) {
        castle.lordStandsAt(step);

        returnFreight(members(10));
        castle.lordStandsAtWithTheConfidant(5);
        castle.kill(castle.lord, CROKIAN, 100);

        assertThat(castle.step()).isEqualTo(7);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20789, 20790, 20791, 20792, 20793, 20804, 20805, 20806, 20807, 20808})
    void everyKind_shouldCount(int monster) {
        castle.lordStandsAt(5);

        castle.kill(castle.lord, monster, 100);

        assertThat(castle.step()).isEqualTo(7);
    }
}
