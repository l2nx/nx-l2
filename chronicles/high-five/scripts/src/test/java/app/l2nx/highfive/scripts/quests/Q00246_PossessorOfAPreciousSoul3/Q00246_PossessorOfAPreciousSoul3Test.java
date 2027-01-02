/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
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
import org.junit.jupiter.params.provider.ValueSource;

/** Only a subclass may do this quest, so the record of the quests never comes as far as its items. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00246_PossessorOfAPreciousSoul3Test {
    private static final String NAME = "Q00246_PossessorOfAPreciousSoul3";
    private static final int LADD = 30721;
    private static final int OSSIAN = 31741;
    private static final int SIGNET_OF_SPLENDOR = 21535;
    private static final int PILGRIM = 21541;
    private static final int JUDGE = 21544;
    private static final int BARAKIEL = 25325;
    private static final int LAST_LETTER = 7679;
    private static final int WATERBINDER = 7591;
    private static final int EVERGREEN = 7592;
    private static final int RAIN_SONG = 7593;
    private static final int RELIC_BOX = 7594;
    private static final int FRAGMENTS = 21725;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q00246_PossessorOfAPreciousSoul3(quests, bag));
    private final Player player = subclass();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "first {0}, then {1}")
    @CsvSource({PILGRIM + "," + JUDGE, JUDGE + "," + PILGRIM})
    void ossian_shouldAskForBothRelics(int first, int second) {
        play.startQuest(player, NAME, 2);

        play.kill(player, first);
        play.kill(player, first);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        assertThat(bag.content()).hasSize(1).containsValue(1L);
        play.kill(player, second);

        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(WATERBINDER, 1L, EVERGREEN, 1L));
        play.click(player, OSSIAN, "31741-5.html");
        play.click(player, OSSIAN, "31741-5.html");
        assertThat(play.pagesOf(player)).containsExactly("31741-5.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "{0} at the step {1}: the item {2} with the chance {3}")
    @CsvSource({
        "21541, 2, 7591, 0.3",
        "21544, 2, 7592, 0.3",
        "21535, 4, 21725, 0.6",
        "21536, 4, 21725, 0.6",
        "21537, 4, 21725, 0.6",
        "21538, 4, 21725, 0.6",
        "21539, 4, 21725, 0.6",
        "21540, 4, 21725, 0.6"
    })
    void monster_shouldGiveItsTrophy_withItsChance(int monster, int step, int trophy, double chance) {
        play.startQuest(player, NAME, step);

        play.kill(player, monster);

        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }

    @ParameterizedTest(name = "without {0}")
    @CsvSource({WATERBINDER + "," + PILGRIM, EVERGREEN + "," + JUDGE})
    void ossian_shouldSendBackToTheHunt_whoHasLostARelic(int lost, int monster) {
        play.startQuest(player, NAME, 3);
        bag.with(WATERBINDER, 1).with(EVERGREEN, 1);
        bag.takeAll(player, lost);

        play.talk(player, OSSIAN);
        play.click(player, OSSIAN, "31741-5.html");
        assertThat(bag.content()).hasSize(1);
        play.kill(player, monster);
        play.talk(player, OSSIAN);

        assertThat(play.pagesOf(player)).containsExactly("31741-4.html", "31741-4.html", "31741-3.html");
    }

    @Test
    void barakiel_shouldGiveAStaff_toEveryMemberOnTheHunt() {
        final Player member = subclass();
        final Player early = subclass();
        play.startQuest(player, NAME, 4);
        play.startQuest(member, NAME, 4);
        play.startQuest(early, NAME, 2);
        // One bag stands for all of them.
        doReturn(false).when(bag).has(any(), eq(RAIN_SONG));
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(player, member, early)))
                .when(party)
                .collectMembers(any());
        when(player.getParty()).thenReturn(party);
        when(player.isInParty()).thenReturn(true);

        play.kill(player, BARAKIEL);

        verify(bag).give(player, RAIN_SONG, 1);
        verify(bag).give(member, RAIN_SONG, 1);
        assertThat(bag.content()).isEqualTo(Map.of(RAIN_SONG, 2L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
        assertThat(play.stepOf(member, NAME)).isEqualTo(5);
        assertThat(play.stepOf(early, NAME)).isEqualTo(2);
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {4, 5})
    void barakiel_shouldGiveOneStaff_alsoToWhoHasLostTheFirst(int step) {
        play.startQuest(player, NAME, step);

        play.kill(player, BARAKIEL);
        play.kill(player, BARAKIEL);

        assertThat(bag.content()).isEqualTo(Map.of(RAIN_SONG, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
    }

    @Test
    void hundredFragments_shouldStandForTheStaff() {
        final Attackable signet = play.npc(SIGNET_OF_SPLENDOR);
        play.startQuest(player, NAME, 4);
        bag.with(FRAGMENTS, 98);

        play.kill(player, signet);
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        play.kill(player, signet);
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
        play.kill(player, signet);

        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENTS, 100L));
        verify(bag, times(2)).collect(player, signet, FRAGMENTS, 1, 100, 0.6);
        play.talk(player, OSSIAN);
        play.click(player, OSSIAN, "31741-9.html");
        play.click(player, OSSIAN, "31741-9.html");
        assertThat(play.pagesOf(player)).containsExactly("31741-7.html", "31741-9.html");
        assertThat(bag.content()).isEqualTo(Map.of(RELIC_BOX, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
    }

    @Test
    void ossian_shouldGiveNoBox_forNinetyNineFragments() {
        play.startQuest(player, NAME, 5);
        bag.with(FRAGMENTS, 99);

        play.talk(player, OSSIAN);
        play.click(player, OSSIAN, "31741-9.html");

        assertThat(play.pagesOf(player)).containsExactly("31741-8.html", "31741-8.html");
        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENTS, 99L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(5);
    }

    @Test
    void ladd_shouldRewardOnce_forTheBox() {
        play.startQuest(player, NAME, 6);

        play.click(player, LADD, "30721-2.html");
        assertThat(bag.content()).isEmpty();
        bag.with(RELIC_BOX, 1);
        play.click(player, LADD, "30721-2.html");
        play.click(player, LADD, "30721-2.html");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30721-2.html");
        assertThat(bag.content()).isEqualTo(Map.of(LAST_LETTER, 1L));
        verify(quests).rewardExperience(player, 719_843, 0);
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.byName(player, NAME).isCompleted()))
                .isTrue();
    }

    @Test
    void baseClass_shouldGetNothing() {
        play.startQuest(player, NAME, 6);
        bag.with(RELIC_BOX, 1);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));

        play.talk(player, LADD);
        play.click(player, LADD, "30721-2.html");

        assertThat(play.pagesOf(player)).containsExactly("no_sub.html", "no_sub.html");
        assertThat(bag.content()).isEqualTo(Map.of(RELIC_BOX, 1L));
    }

    private Player subclass() {
        final Player someone = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(someone, 1));
        return someone;
    }
}
