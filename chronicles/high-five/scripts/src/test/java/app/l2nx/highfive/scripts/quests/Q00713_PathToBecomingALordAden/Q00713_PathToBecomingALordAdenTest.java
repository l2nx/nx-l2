/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00713_PathToBecomingALordAden;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.lordship.LordPlay;
import java.util.ArrayList;
import java.util.List;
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
class Q00713_PathToBecomingALordAdenTest {
    private static final int LOGAN = 35274;
    private static final int ORVEN = 30857;
    private static final int SUPPLY_LEADER = 20669;
    private static final int SUPPLY = 20665;

    private LordPlay castle;
    private final List<Player> followers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        castle = LordPlay.aden();
        followers.addAll(List.of(castle.first, castle.second, castle.member(21), castle.member(22), castle.member(23)));
    }

    @AfterEach
    void tearDown() {
        castle.close();
    }

    private void finishTheErrand(Player follower) {
        WorldLoopExtension.runInPass(() -> Q00713_PathToBecomingALordAden.countFollower(castle.quests, follower));
    }

    @Test
    void lord_shouldReachTheEnd_whenTheOrcsFallFirst() {
        castle.play.click(castle.lord, LOGAN, "35274-02.html");
        castle.play.talk(castle.lord, LOGAN);
        castle.play.talk(castle.lord, ORVEN);
        castle.play.click(castle.lord, ORVEN, "30857-02.html");
        castle.play.click(castle.lord, ORVEN, "30857-03.html");
        castle.play.talk(castle.lord, ORVEN);
        castle.kill(castle.lord, SUPPLY, 60);
        castle.kill(castle.lord, SUPPLY_LEADER, 39);
        assertThat(castle.step()).isEqualTo(2);
        castle.kill(castle.lord, SUPPLY, 1);
        assertThat(castle.step()).isEqualTo(3);
        castle.play.talk(castle.lord, ORVEN);
        followers.subList(0, 4).forEach(this::finishTheErrand);
        assertThat(castle.step()).isEqualTo(3);
        finishTheErrand(followers.getLast());
        assertThat(castle.step()).isEqualTo(6);
        castle.play.talk(castle.lord, ORVEN);
        castle.play.talk(castle.lord, ORVEN);

        assertThat(castle.step()).isEqualTo(7);
        assertThat(castle.play.pagesOf(castle.lord))
                .containsExactly(
                        "35274-02.html",
                        "35274-03.html",
                        "30857-01.html",
                        "30857-02.html",
                        "30857-03.html",
                        "30857-04.html",
                        "30857-04.html",
                        "30857-06.html",
                        "30857-06.html");
    }

    @Test
    void lord_shouldReachTheEnd_whenTheFollowersAreReadyFirst() {
        castle.lordStandsAt(2);
        castle.kill(castle.lord, SUPPLY, 30);
        followers.subList(0, 4).forEach(this::finishTheErrand);
        assertThat(castle.step()).isEqualTo(2);
        finishTheErrand(followers.getLast());
        assertThat(castle.step()).isEqualTo(4);
        castle.play.talk(castle.lord, ORVEN);
        castle.kill(castle.lord, SUPPLY, 69);
        assertThat(castle.step()).isEqualTo(4);
        castle.kill(castle.lord, SUPPLY, 1);
        assertThat(castle.step()).isEqualTo(5);
        castle.play.talk(castle.lord, ORVEN);

        assertThat(castle.step()).isEqualTo(7);
        assertThat(castle.play.pagesOf(castle.lord)).containsExactly("30857-05.html", "30857-06.html");
    }

    @Test
    void follower_shouldCountOnce() {
        castle.lordStandsAt(2);
        for (int i = 0; i < 5; i++) {
            finishTheErrand(castle.first);
        }
        followers.subList(1, 4).forEach(this::finishTheErrand);
        assertThat(castle.step()).isEqualTo(2);

        finishTheErrand(followers.getLast());

        assertThat(castle.step()).isEqualTo(4);
    }

    @Test
    void onlyAMemberOfTheClan_shouldCount_whileTheLordIsInTheGame() {
        castle.lordStandsAt(2);
        followers.subList(0, 4).forEach(this::finishTheErrand);

        finishTheErrand(castle.stranger);
        finishTheErrand(castle.player(31, null));
        finishTheErrand(castle.lord);
        castle.lordLeavesTheGame();
        finishTheErrand(followers.getLast());
        castle.lordReturns();
        assertThat(castle.step()).isEqualTo(2);

        finishTheErrand(followers.getLast());
        assertThat(castle.step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "the lord at step {0}")
    @ValueSource(ints = {1, 4, 5, 6, 7})
    void followers_shouldChangeNothing_atAnotherStep(int step) {
        castle.lordStandsAt(step);

        followers.forEach(this::finishTheErrand);

        assertThat(castle.step()).isEqualTo(step);
    }

    @Test
    void orcs_shouldCountForTheLordWhoKillsThem() {
        castle.lordStandsAt(4);
        castle.together(castle.first, castle.lord);

        castle.kill(castle.first, SUPPLY, 1);
        castle.kill(castle.lord, SUPPLY, 99);

        assertThat(castle.step()).isEqualTo(4);
    }
}
