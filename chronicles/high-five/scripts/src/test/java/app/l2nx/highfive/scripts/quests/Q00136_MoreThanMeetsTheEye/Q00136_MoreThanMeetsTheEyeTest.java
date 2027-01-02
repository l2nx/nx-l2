/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00136_MoreThanMeetsTheEye;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00136_MoreThanMeetsTheEyeTest {
    private static final String NAME = "Q00136_MoreThanMeetsTheEye";
    private static final int HARDIN = 30832;
    private static final int ERRICKIN = 30701;
    private static final int CLAYTON = 30464;
    private static final int JAGUAR = 20250;
    private static final int GHOST = 20636;
    private static final int ECTOPLASM = 9787;
    private static final int STABILIZED = 9786;
    private static final int INSTRUCTIONS = 9788;
    private static final int CRYSTAL = 9789;
    private static final int SEALBOOK = 9790;
    private static final int TRANSFORMATION_SEALBOOK = 9648;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00136_MoreThanMeetsTheEye(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"49, 30832-02.htm", "50, 30832-01.htm"})
    void hardin_shouldAsk_fromLevel50(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, HARDIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void research_shouldBeReadPageByPage_untilTheHunt() {
        when(player.getLevel()).thenReturn(50);

        play.click(player, HARDIN, "30832-03.htm");
        play.talk(player, HARDIN);
        play.click(player, HARDIN, "30832-05.html");
        play.click(player, HARDIN, "30832-06.html");
        play.click(player, HARDIN, "30832-07.html");
        play.talk(player, HARDIN);
        play.talk(player, ERRICKIN);
        play.click(player, ERRICKIN, "30701-03.html");
        play.click(player, ERRICKIN, "30701-03.html");
        play.talk(player, ERRICKIN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30832-03.htm",
                        "30832-04.html",
                        "30832-05.html",
                        "30832-06.html",
                        "30832-07.html",
                        "30832-08.html",
                        "30701-02.html",
                        "30701-03.html",
                        "30701-04.html");
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "the ghost {0} with {1} held and a draw of {2}")
    @CsvSource({
        "20636, 0, 0, 1",
        "20637, 0, 39, 2",
        "20637, 0, 40, 1",
        "20638, 0, 89, 2",
        "20638, 0, 90, 1",
        "20639, 0, 289, 3",
        "20639, 0, 290, 2",
        "20639, 32, 289, 3",
        "20639, 33, 290, 1",
        "20639, 33, 289, 2",
        "20639, 34, 0, 1"
    })
    void ghost_shouldGiveItsEctoplasms(int ghost, int held, int draw, long given) {
        startedAt(3);
        hold(ECTOPLASM, held);

        killWhenDrawn(ghost, draw);

        assertThat(bag.count(player, ECTOPLASM)).isEqualTo(held + given);
        assertThat(bag.chanceOf(ECTOPLASM)).isEqualTo(1);
        assertThat(step()).isEqualTo((held + given) == 35 ? 4 : 3);
    }

    @Test
    void monsters_shouldGiveNothing_toAStranger_norAfterTheQuest() {
        play.kill(player, GHOST);
        play.kill(player, JAGUAR);
        play.finishQuest(player, NAME);
        play.kill(player, GHOST);
        play.kill(player, JAGUAR);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void errickin_shouldTakeTheEctoplasms_andGiveTheStabilizedOneAtTheNextTalk() {
        startedAt(4);
        bag.with(ECTOPLASM, 34);

        play.talk(player, ERRICKIN);
        assertThat(bag.content()).isEqualTo(Map.of(ECTOPLASM, 34L));
        play.kill(player, GHOST);
        assertThat(bag.content()).isEqualTo(Map.of(ECTOPLASM, 35L));
        play.talk(player, ERRICKIN);
        assertThat(bag.content()).isEmpty();
        play.kill(player, GHOST);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(4);
        play.talk(player, ERRICKIN);
        play.talk(player, ERRICKIN);

        assertThat(bag.content()).isEqualTo(Map.of(STABILIZED, 1L));
        assertThat(step()).isEqualTo(5);
        assertThat(play.pagesOf(player))
                .containsExactly("30701-04.html", "30701-05.html", "30701-06.html", "30701-07.html");
    }

    @Test
    void hardin_shouldTakeTheStabilizedEctoplasmOnce_andLeadOnAfterAClosedWindow() {
        startedAt(5);

        play.talk(player, HARDIN);
        play.click(player, HARDIN, "30832-11.html");
        play.click(player, HARDIN, "30832-14.html");
        assertThat(step()).isEqualTo(5);
        play.talk(player, ERRICKIN);
        play.talk(player, ERRICKIN);
        assertThat(bag.content()).isEqualTo(Map.of(STABILIZED, 1L));
        play.talk(player, HARDIN);
        play.talk(player, HARDIN);
        play.talk(player, ERRICKIN);
        assertThat(bag.content()).isEmpty();
        play.click(player, HARDIN, "30832-11.html");
        play.talk(player, HARDIN);
        play.click(player, HARDIN, "30832-13.html");
        play.click(player, HARDIN, "30832-14.html");
        play.click(player, HARDIN, "30832-14.html");

        assertThat(bag.content()).isEqualTo(Map.of(INSTRUCTIONS, 1L));
        assertThat(step()).isEqualTo(6);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30832-08.html",
                        "noquest.htm",
                        "noquest.htm",
                        "30701-07.html",
                        "30701-07.html",
                        "30832-09.html",
                        "30832-10.html",
                        "30701-07.html",
                        "30832-11.html",
                        "30832-12.html",
                        "30832-13.html",
                        "30832-14.html");
    }

    @Test
    void clayton_shouldNeedTheInstructions_whichHardinGivesAgain() {
        startedAt(6);

        play.talk(player, CLAYTON);
        play.click(player, CLAYTON, "30464-03.html");
        assertThat(step()).isEqualTo(6);
        play.talk(player, HARDIN);
        play.talk(player, HARDIN);
        assertThat(bag.content()).isEqualTo(Map.of(INSTRUCTIONS, 1L));
        play.click(player, CLAYTON, "30464-03.html");
        play.click(player, CLAYTON, "30464-03.html");
        play.talk(player, HARDIN);

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(7);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30464-02.html",
                        "noquest.htm",
                        "30832-15.html",
                        "30832-15.html",
                        "30464-03.html",
                        "30832-15.html");
    }

    @Test
    void crystals_shouldBecomeASealbookOnce_alsoWhenOneWasLost() {
        startedAt(7);
        bag.with(CRYSTAL, 3);

        play.kill(player, JAGUAR);
        assertThat(step()).isEqualTo(7);
        play.kill(player, JAGUAR);
        assertThat(step()).isEqualTo(8);
        assertThat(bag.chanceOf(CRYSTAL)).isEqualTo(1);
        bag.take(player, CRYSTAL, 1);
        play.talk(player, CLAYTON);
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 4L));
        play.kill(player, JAGUAR);
        play.kill(player, JAGUAR);
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 5L));
        play.talk(player, CLAYTON);
        play.talk(player, CLAYTON);

        assertThat(bag.content()).isEqualTo(Map.of(SEALBOOK, 1L));
        assertThat(step()).isEqualTo(9);
        assertThat(play.pagesOf(player)).containsExactly("30464-04.html", "30464-05.html", "30464-06.html");
    }

    @Test
    void hardin_shouldPayOnce_forTheSealbook() {
        startedAt(9);

        play.talk(player, HARDIN);
        play.click(player, HARDIN, "30832-17.html");
        play.click(player, HARDIN, "30832-19.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, CLAYTON);
        play.talk(player, CLAYTON);
        assertThat(bag.content()).isEqualTo(Map.of(SEALBOOK, 1L));
        play.talk(player, HARDIN);
        assertThat(bag.content()).isEmpty();
        play.click(player, HARDIN, "30832-17.html");
        play.talk(player, HARDIN);
        play.talk(player, CLAYTON);
        play.click(player, HARDIN, "30832-19.html");
        play.click(player, HARDIN, "30832-19.html");
        play.talk(player, HARDIN);

        assertThat(bag.content()).isEqualTo(Map.of(TRANSFORMATION_SEALBOOK, 1L, ADENA, 67_550L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30832-15.html",
                        "noquest.htm",
                        "noquest.htm",
                        "30464-06.html",
                        "30464-06.html",
                        "30832-16.html",
                        "30832-17.html",
                        "30832-18.html",
                        "30464-06.html",
                        "30832-19.html",
                        "alreadycompleted.htm");
    }

    @Test
    void concoction_shouldBeDrunk_alsoAfterAClosedWindow() {
        startedAt(9);
        bag.with(SEALBOOK, 1);

        play.talk(player, HARDIN);
        play.talk(player, HARDIN);
        play.talk(player, HARDIN);
        play.click(player, HARDIN, "30832-18.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30832-16.html", "30832-17.html", "30832-18.html", "30832-18.html");
    }

    @Test
    void transformation_shouldBeOpen_onlyAfterTheQuest() {
        startedAt(9);
        bag.with(SEALBOOK, 1);
        play.talk(player, HARDIN);
        assertThat(isCompleted()).isFalse();

        play.click(player, HARDIN, "30832-19.html");

        assertThat(isCompleted()).isTrue();
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen_andForgetWhatWasHandedIn() {
        when(player.getLevel()).thenReturn(50);
        startedAt(5);
        bag.with(STABILIZED, 1);
        play.talk(player, HARDIN);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, HARDIN);
        play.click(player, HARDIN, "30832-03.htm");
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(5));
        play.talk(player, HARDIN);

        assertThat(play.pagesOf(player))
                .containsExactly("30832-09.html", "30832-01.htm", "30832-03.htm", "30832-08.html");
    }

    private void killWhenDrawn(int ghost, int draw) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(1000)).thenReturn(draw);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.kill(player, ghost);
        }
    }

    private void hold(int item, int count) {
        if (count > 0) {
            bag.with(item, count);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    /** As SkillLearning asks, by the name of the quest. */
    private boolean isCompleted() {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, NAME).isCompleted());
    }
}
