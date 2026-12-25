/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00115_TheOtherSideOfTruth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00115_TheOtherSideOfTruthTest {
    private static final String NAME = "Q00115_TheOtherSideOfTruth";
    private static final int MISA = 32018;
    private static final int RAFFORTY = 32020;
    private static final int KIER = 32022;
    private static final int SCULPTURE = 32021;
    private static final int MISAS_LETTER = 8079;
    private static final int RAFFORTYS_LETTER = 8080;
    private static final int TABLET = 8081;
    private static final int REPORT = 8082;
    private static final int ADENA = 57;
    private static final String PICK_UP = "32021-02.html";
    private static final String IGNORE = "32021-03.html";
    private static final String CHECK_THE_GROUND = "32021-06.html";

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q00115_TheOtherSideOfTruth(quests, bag));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"52, 32020-03.html", "53, 32020-01.htm"})
    void rafforty_shouldAskForTheLevel(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void lettersAndReport_shouldChangeHandsOnce() {
        when(player.getLevel()).thenReturn(53);
        play.click(player, RAFFORTY, "32020-02.html");

        play.talk(player, MISA);
        play.talk(player, MISA);
        assertThat(bag.content()).isEqualTo(Map.of(MISAS_LETTER, 1L));
        clickTwice(RAFFORTY, "32020-07.html");
        assertThat(bag.content()).isEmpty();
        clickTwice(RAFFORTY, "32020-10.html");
        clickTwice(RAFFORTY, "32020-15.html");
        play.talk(player, RAFFORTY);
        play.talk(player, RAFFORTY);
        assertThat(bag.content()).isEqualTo(Map.of(RAFFORTYS_LETTER, 1L));
        clickTwice(MISA, "32018-05.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(7);

        play.startQuest(player, NAME, 8);
        clickTwice(KIER, "32022-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(REPORT, 1L));
        clickTwice(RAFFORTY, "32020-23.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void whoRefusesTheOffer_shouldBeWelcomeAgain() {
        when(player.getLevel()).thenReturn(53);
        play.startQuest(player, NAME, 3);

        play.click(player, RAFFORTY, "32020-12.html");
        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly("32020-12.html", "32020-01.htm");
    }

    @ParameterizedTest(name = "at step {1} the NPC {0} gives {2} again")
    @CsvSource({"32018, 2, 8079", "32020, 6, 8080", "32022, 9, 8082", "32021, 12, 8081", "32079, 12, 8081"})
    void lostItem_shouldBeGivenAgain_butOnlyOne(int npc, int step, int item) {
        play.startQuest(player, NAME, step);

        play.talk(player, npc);
        play.talk(player, npc);

        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "{0}, {1}, {2}, {3}")
    @CsvSource({
        "32021, 32077, 32078, 32079",
        "32079, 32078, 32077, 32021",
        "32077, 32079, 32021, 32078",
        "32078, 32021, 32079, 32077"
    })
    void tablet_shouldLieAtTheThirdSculpture_whicheverComesFirst(int first, int second, int third, int last) {
        play.startQuest(player, NAME, 7);

        for (int sculpture : new int[] {first, first, second, first, second, third, last}) {
            play.talk(player, sculpture);
        }
        // Nothing is taken from under the third yet, so the last one is only the third to be searched too.
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32021-07.html",
                        "32021-04.html",
                        "32021-07.html",
                        "32021-04.html",
                        "32021-04.html",
                        "32021-01.html",
                        "32021-01.html");
        play.click(player, first, PICK_UP);
        play.click(player, last, CHECK_THE_GROUND);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(7);

        play.click(player, third, PICK_UP);
        play.click(player, third, PICK_UP);
        play.click(player, last, PICK_UP);
        play.talk(player, third);
        play.talk(player, last);
        play.click(player, third, CHECK_THE_GROUND);
        assertThat(step()).isEqualTo(7);
        play.click(player, last, CHECK_THE_GROUND);

        assertThat(bag.content()).isEqualTo(Map.of(TABLET, 1L));
        assertThat(step()).isEqualTo(8);
        assertThat(play.pagesOf(player).subList(7, 16))
                .containsExactly(
                        "noquest.htm",
                        "noquest.htm",
                        PICK_UP,
                        "noquest.htm",
                        "noquest.htm",
                        "32021-04.html",
                        "32021-05.html",
                        "noquest.htm",
                        CHECK_THE_GROUND);
    }

    @ParameterizedTest(name = "{0} is ignored")
    @CsvSource({"32021", "32077", "32078", "32079"})
    void whoLeavesTheTablet_shouldBeSentBackForIt(int ignored) {
        play.startQuest(player, NAME, 7);
        final int[] others = IntStream.of(32021, 32077, 32078, 32079)
                .filter(sculpture -> sculpture != ignored)
                .toArray();
        play.talk(player, others[0]);
        play.talk(player, others[1]);
        play.click(player, ignored, IGNORE);
        play.talk(player, ignored);
        play.click(player, others[2], CHECK_THE_GROUND);
        assertThat(step()).isEqualTo(8);
        assertThat(bag.content()).isEmpty();

        play.startQuest(player, NAME, 10);
        clickTwice(RAFFORTY, "finish");
        play.talk(player, RAFFORTY);
        assertThat(step()).isEqualTo(11);
        assertThat(bag.content()).isEmpty();
        play.talk(player, SCULPTURE);
        assertThat(step()).isEqualTo(12);
        play.talk(player, RAFFORTY);
        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player))
                .endsWith("32020-26.html", "32020-29.html", "32021-09.html", "32020-30.html", "alreadycompleted.htm");
        assertThat(bag.content()).containsEntry(ADENA, 115_673L);
        verify(quests).rewardExperience(player, 493_595, 40_442);
    }

    @ParameterizedTest
    @CsvSource({"finish, 32020-25.html", "finish2, 32020-27.html"})
    void rafforty_shouldPayForTheTabletOnce(String answer, String page) {
        play.startQuest(player, NAME, 10);
        bag.with(TABLET, 1);

        clickTwice(RAFFORTY, answer);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(bag.content()).containsEntry(ADENA, 115_673L);
        verify(quests).rewardExperience(player, 493_595, 40_442);
    }

    private void clickTwice(int npc, String event) {
        play.click(player, npc, event);
        play.click(player, npc, event);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
