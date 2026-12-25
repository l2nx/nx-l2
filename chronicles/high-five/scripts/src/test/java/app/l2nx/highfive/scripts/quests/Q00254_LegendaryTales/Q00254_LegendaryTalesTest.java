/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00254_LegendaryTales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00254_LegendaryTalesTest {
    private static final String NAME = "Q00254_LegendaryTales";
    private static final int GILMORE = 30754;
    private static final int EMERALD_HORN = 25718;
    private static final int MUSCLE_BOMBER = 25724;
    private static final int SKULL = 17249;

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00254_LegendaryTales(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"79, 30754-00.htm", "80, 30754-01.htm"})
    void gilmore_shouldWarnTheWeak_belowLevel80(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GILMORE);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void challenge_shouldBeAccepted_afterItsPages() {
        when(player.getLevel()).thenReturn(80);

        play.click(player, GILMORE, "30754-02.html");
        play.click(player, GILMORE, "30754-03.html");
        play.click(player, GILMORE, "30754-04.htm");
        play.click(player, GILMORE, "30754-05.html");
        play.talk(player, GILMORE);

        assertThat(play.pagesOf(player))
                .containsExactly("30754-02.html", "30754-03.html", "30754-04.htm", "30754-05.html", "30754-06.html");
        assertThat(step()).isEqualTo(1);
    }

    @ParameterizedTest(name = "the dragon {0}")
    @CsvSource({
        "25718, 30754-16.html, 30754-22.html",
        "25719, 30754-17.html, 30754-23.html",
        "25720, 30754-18.html, 30754-24.html",
        "25721, 30754-19.html, 30754-25.html",
        "25722, 30754-16.html, 30754-26.html",
        "25723, 30754-17.html, 30754-27.html",
        "25724, 30754-18.html, 30754-28.html"
    })
    void gilmore_shouldKnowTheSkullOfEachDragon(int dragon, String missing, String found) {
        play.startQuest(player, NAME, 1);

        play.click(player, GILMORE, Integer.toString(dragon));
        play.kill(player, dragon);
        play.kill(player, dragon);
        play.talk(player, GILMORE);
        play.click(player, GILMORE, "30754-15.html");
        play.click(player, GILMORE, Integer.toString(dragon));
        play.click(player, GILMORE, "30754-21.html");
        play.click(player, GILMORE, "30754-20.html");

        assertThat(play.pagesOf(player))
                .containsExactly(missing, "30754-14.htm", "30754-15.html", found, "30754-21.html", "30754-20.html");
        assertThat(bag.count(player, SKULL)).isOne();
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void lastDragon_shouldSendBackToGilmore() {
        play.startQuest(player, NAME, 1);

        killAllBut(MUSCLE_BOMBER);
        play.kill(player, EMERALD_HORN);
        assertThat(bag.count(player, SKULL)).isEqualTo(6);
        assertThat(step()).isEqualTo(1);
        play.kill(player, MUSCLE_BOMBER);
        play.talk(player, GILMORE);
        play.click(player, GILMORE, "30754-08.html");

        assertThat(bag.count(player, SKULL)).isEqualTo(7);
        assertThat(step()).isEqualTo(2);
        assertThat(play.pagesOf(player)).containsExactly("30754-07.html", "30754-08.html");
    }

    @Test
    void lostSkull_shouldBeReplacedByAnyDragon() {
        play.startQuest(player, NAME, 1);
        play.kill(player, EMERALD_HORN);
        bag.takeAll(player, SKULL);
        killAllBut(EMERALD_HORN);
        assertThat(step()).isEqualTo(2);

        play.talk(player, GILMORE);
        play.click(player, GILMORE, "13467");
        verify(bag, never()).reward(any(), anyInt(), anyLong());
        play.kill(player, MUSCLE_BOMBER);
        play.kill(player, MUSCLE_BOMBER);
        play.talk(player, GILMORE);

        assertThat(play.pagesOf(player)).containsExactly("30754-12.htm", "noquest.htm", "30754-07.html");
        assertThat(bag.count(player, SKULL)).isEqualTo(7);
        assertThat(step()).isEqualTo(2);
    }

    /** The old quest kept the slain dragons under another name. */
    @Test
    void skullsOfAnEarlierHunt_shouldNotStopTheQuest() {
        play.startQuest(player, NAME, 1);
        bag.with(SKULL, 3);

        for (int dragon = EMERALD_HORN; dragon <= MUSCLE_BOMBER; dragon++) {
            play.kill(player, dragon);
        }

        assertThat(bag.count(player, SKULL)).isEqualTo(7);
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "the weapon {0}")
    @ValueSource(ints = {13457, 13458, 13459, 13460, 13461, 13462, 13463, 13464, 13465, 13466, 13467})
    void gilmore_shouldGiveTheChosenWeapon_once(int weapon) {
        play.startQuest(player, NAME, 2);
        bag.with(SKULL, 7);

        play.click(player, GILMORE, Integer.toString(weapon));
        play.click(player, GILMORE, Integer.toString(weapon));
        play.talk(player, GILMORE);

        verify(bag).reward(player, weapon, 1);
        assertThat(play.pagesOf(player)).containsExactly("30754-09.html", "30754-29.html");
    }

    @Test
    void skull_shouldGoToEveryMemberOnTheQuest_whoIsThere() {
        final Player killer = play.player();
        final Player farAway = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player, farAway)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        when(farAway.getX()).thenReturn(50_000);
        play.startQuest(killer, NAME, 1);
        play.startQuest(player, NAME, 1);
        play.startQuest(farAway, NAME, 1);
        doReturn(0L).when(bag).count(any(), eq(SKULL));

        play.kill(killer, EMERALD_HORN);

        verify(bag).give(killer, SKULL, 1);
        verify(bag).give(player, SKULL, 1);
        verify(bag, never()).give(eq(farAway), anyInt(), anyLong());
    }

    private void killAllBut(int spared) {
        for (int dragon = EMERALD_HORN; dragon <= MUSCLE_BOMBER; dragon++) {
            if (dragon != spared) {
                play.kill(player, dragon);
            }
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
