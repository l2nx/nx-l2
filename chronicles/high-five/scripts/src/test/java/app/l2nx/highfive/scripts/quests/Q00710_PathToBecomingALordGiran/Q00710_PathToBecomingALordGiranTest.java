/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00710_PathToBecomingALordGiran;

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
class Q00710_PathToBecomingALordGiranTest {
    private static final int SAUL = 35184;
    private static final int GESTO = 30511;
    private static final int FELTON = 30879;
    private static final int CARGO_BOX = 32243;
    private static final int PIRATE = 20832;
    private static final int SEAL = 13014;
    private static final int BOX = 13013;

    private LordPlay castle;

    @BeforeEach
    void setUp() {
        castle = LordPlay.giran();
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    @Test
    void lord_shouldBeLedFromStepToStep() {
        castle.play.click(castle.lord, SAUL, "35184-02.html");
        castle.play.click(castle.lord, SAUL, "35184-03.html");
        castle.play.talk(castle.lord, SAUL);
        castle.play.talk(castle.lord, SAUL);
        castle.play.talk(castle.lord, GESTO);
        castle.play.click(castle.lord, GESTO, "30511-02.html");
        castle.play.click(castle.lord, GESTO, "30511-03.html");
        castle.play.talk(castle.lord, GESTO);
        castle.play.talk(castle.lord, FELTON);
        castle.play.click(castle.lord, FELTON, "30879-02.html");
        castle.play.talk(castle.lord, FELTON);
        castle.play.talk(castle.lord, GESTO);
        castle.play.talk(castle.lord, CARGO_BOX);
        castle.play.talk(castle.lord, CARGO_BOX);
        assertThat(castle.bag.content()).isEqualTo(Map.of(SEAL, 1L));
        assertThat(castle.step()).isEqualTo(5);
        castle.play.talk(castle.lord, GESTO);
        castle.play.talk(castle.lord, GESTO);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(7);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35184-02.html",
                        "35184-03.html",
                        "35184-04.html",
                        "35184-05.html",
                        "30511-01.html",
                        "30511-02.html",
                        "30511-03.html",
                        "30511-04.html",
                        "30879-01.html",
                        "30879-02.html",
                        "30879-03.html",
                        "30511-04.html",
                        "32243-01.html",
                        "32243-02.html",
                        "30511-05.html",
                        "30511-06.html");
    }

    @Test
    void lostSeal_shouldBeTakenOffTheBoxAgain() {
        castle.lordStandsAt(5);
        castle.play.talk(castle.lord, GESTO);
        assertThat(castle.step()).isEqualTo(5);

        castle.play.talk(castle.lord, CARGO_BOX);
        assertThat(castle.bag.content()).isEqualTo(Map.of(SEAL, 1L));
        castle.play.talk(castle.lord, GESTO);

        assertThat(castle.step()).isEqualTo(7);
        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("30511-04.html", "32243-02.html", "30511-05.html");
    }

    @ParameterizedTest(name = "the pirate {0}")
    @ValueSource(ints = {20832, 20833, 20835, 21602, 21603, 21604, 21605, 21606, 21607, 21608, 21609})
    void pirate_shouldHaveABox_forTheLordWhoKillsIt(int pirate) {
        castle.lordStandsAt(7);
        castle.together(castle.first, castle.lord);
        castle.kill(castle.first, pirate, 1);
        assertThat(castle.bag.content()).isEmpty();

        castle.kill(castle.lord, pirate, 1);

        assertThat(castle.bag.content()).isEqualTo(Map.of(BOX, 1L));
    }

    @Test
    void threeHundredBoxes_shouldBeBrought_alsoWhenSomeWereLost() {
        castle.lordStandsAt(7);
        castle.kill(castle.lord, PIRATE, 299);
        assertThat(castle.step()).isEqualTo(7);
        castle.kill(castle.lord, PIRATE, 1);
        assertThat(castle.step()).isEqualTo(8);

        castle.bag.take(castle.lord, BOX, 1);
        castle.play.talk(castle.lord, GESTO);
        assertThat(castle.bag.content()).isEqualTo(Map.of(BOX, 299L));
        castle.kill(castle.lord, PIRATE, 2);
        assertThat(castle.bag.content()).isEqualTo(Map.of(BOX, 300L));
        castle.play.talk(castle.lord, GESTO);
        castle.play.talk(castle.lord, GESTO);

        assertThat(castle.bag.content()).isEmpty();
        assertThat(castle.step()).isEqualTo(9);
        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("30511-06.html", "30511-07.html", "30511-07.html");
    }
}
