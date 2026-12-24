/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00222_TestOfTheDuelist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00222_TestOfTheDuelistTest {
    private static final String NAME = "Q00222_TestOfTheDuelist";
    private static final int KAIEN = 30623;
    private static final int[] TROPHIES_OF_THE_TERRITORIES = {2768, 2769, 2770, 2771, 2772, 2773, 2774, 2775, 2776, 2777
    };
    private static final int[] TROPHIES_OF_THE_KINGDOM = {2779, 2780, 2781, 2782, 2783};
    private static final int ORDER_GLUDIO = 2763;
    private static final int FINAL_ORDER = 2778;
    private static final int MARK = 2762;
    private static final int EXCURO = 20214;
    private static final int EXCUROS_SKIN = 2779;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q00222_TestOfTheDuelist(quests, bag));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of the level {1}: {2}")
    @CsvSource({
        "WARRIOR, 39, 30623-03.htm",
        "ELVEN_KNIGHT, 39, 30623-03.htm",
        "PALUS_KNIGHT, 39, 30623-03.htm",
        "ORC_MONK, 39, 30623-03.htm",
        "WARRIOR, 38, 30623-01.html",
        "ORC_RAIDER, 39, 30623-02.html",
        "ORC_RAIDER, 38, 30623-02.html"
    })
    void kaien_shouldOfferTheTest_toHisClassesFromLevel39(PlayerClass playerClass, int level, String page) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, KAIEN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest
    @CsvSource({"ORC, ORC_MONK, 30623-05.htm", "HUMAN, WARRIOR, 30623-04.htm"})
    void kaien_shouldExplainTheMark_toOrcsInOtherWords(Race race, PlayerClass playerClass, String page) {
        when(player.getPlayerClass()).thenReturn(playerClass);
        when(player.getLevel()).thenReturn(39);
        when(player.getRace()).thenReturn(race);

        play.click(player, KAIEN, "30623-04.htm");

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void list_shouldBeHeardAgain_afterTheWindowWasClosed_andNeverTakeAStepBack() {
        play.startQuest(player, NAME, 1);

        play.talk(player, KAIEN);
        play.click(player, KAIEN, "30623-08.html");
        assertThat(step()).isEqualTo(2);
        play.startQuest(player, NAME, 3);
        play.click(player, KAIEN, "30623-08.html");

        assertThat(play.pagesOf(player)).containsExactly("30623-07.html", "30623-08.html", "30623-08.html");
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "{0} leaves {1}")
    @CsvSource({
        "20085, 2768",
        "20090, 2769",
        "20234, 2770",
        "20202, 2771",
        "20270, 2772",
        "20552, 2773",
        "20582, 2774",
        "20564, 2775",
        "20601, 2776",
        "20602, 2777"
    })
    void territories_shouldAskForTenVictoriesOverEach(int monster, int trophy) {
        play.startQuest(player, NAME, 2);
        hold(TROPHIES_OF_THE_TERRITORIES, 10);
        bag.with(ORDER_GLUDIO, 1).with(trophy, -2);

        play.kill(player, monster);
        play.talk(player, KAIEN);
        play.click(player, KAIEN, "30623-16.html");
        assertThat(step()).isEqualTo(2);
        assertThat(bag.count(player, trophy)).isEqualTo(9);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(step()).isEqualTo(3);
        assertThat(bag.count(player, trophy)).isEqualTo(10);
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
        play.talk(player, KAIEN);
        play.click(player, KAIEN, "30623-16.html");
        play.click(player, KAIEN, "30623-16.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30623-14.html", "noquest.htm", "30623-13.html", "30623-16.html");
        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).isEqualTo(Map.of(FINAL_ORDER, 1L));
    }

    @ParameterizedTest(name = "{0} leaves {1}")
    @CsvSource({"20214, 2779", "20217, 2780", "20554, 2781", "20588, 2782", "20604, 2783"})
    void finalTest_shouldAskForThreeVictoriesOverEach(int monster, int trophy) {
        play.startQuest(player, NAME, 4);
        hold(TROPHIES_OF_THE_KINGDOM, 3);
        bag.with(trophy, -2);

        play.kill(player, monster);
        play.talk(player, KAIEN);
        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).doesNotContainKeys(MARK, Inventory.ADENA_ID);
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(step()).isEqualTo(5);
        assertThat(bag.count(player, trophy)).isEqualTo(3);
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
        play.talk(player, KAIEN);
        play.talk(player, KAIEN);

        assertThat(play.pagesOf(player)).containsExactly("30623-17.html", "30623-18.html", "alreadycompleted.htm");
        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 161_806L).containsEntry(MARK, 1L);
        verify(quests, times(1)).rewardExperience(player, 894_888, 61_408);
    }

    @ParameterizedTest(name = "step {0}")
    @CsvSource({"3, 20085, 2768, 10", "5, 20214, 2779, 3"})
    void hunt_shouldGoOn_forWhoHasLostATrophy(int step, int monster, int trophy, int needed) {
        play.startQuest(player, NAME, step);
        bag.with(trophy, needed - 1);

        play.kill(player, monster);

        assertThat(bag.count(player, trophy)).isEqualTo(needed);
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void finalTest_shouldCount_whenAFriendStrikesTheLastBlow() {
        final Player friend = friendOfThePlayer();
        play.startQuest(player, NAME, 4);

        play.kill(friend, EXCURO);

        assertThat(bag.content()).isEqualTo(Map.of(EXCUROS_SKIN, 1L));
    }

    @Test
    void finalTest_shouldCountForWhoStillNeedsTheVictory() {
        final Player friend = friendOfThePlayer();
        play.startQuest(player, NAME, 4);
        play.startQuest(friend, NAME, 4);
        hold(TROPHIES_OF_THE_KINGDOM, 3);
        bag.with(EXCUROS_SKIN, -3);
        doReturn(3L).when(bag).count(friend, EXCUROS_SKIN);

        for (int victory = 1; victory <= 3; victory++) {
            play.kill(friend, EXCURO);
        }

        assertThat(step()).isEqualTo(5);
        assertThat(play.stepOf(friend, NAME)).isEqualTo(4);
    }

    private Player friendOfThePlayer() {
        final Player friend = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(friend, player)))
                .when(party)
                .collectMembers(any());
        when(friend.getParty()).thenReturn(party);
        return friend;
    }

    private void hold(int[] trophies, int count) {
        for (int trophy : trophies) {
            bag.with(trophy, count);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
