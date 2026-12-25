/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00279_TargetOfOpportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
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
class Q00279_TargetOfOpportunityTest {
    private static final String NAME = "Q00279_TargetOfOpportunity";
    private static final int JERIAN = 32302;
    private static final int COSMIC_SCOUT = 22373;
    private static final int FIRST_COMPONENT = 15517;
    private static final int LAST_COMPONENT = 15520;

    private final Bag bag = spy(new Bag());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00279_TargetOfOpportunity(new Quests(), bag));
        player = play.player();
        when(player.getLevel()).thenReturn(82);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"81, 32302-02.html", "82, 32302-01.htm"})
    void jerian_shouldTellOfTheTower_fromLevel82(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, JERIAN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"22373, 15517", "22374, 15518", "22375, 15519", "22376, 15520"})
    void component_shouldComeFromItsMonster_once(int monster, int component) {
        play.startQuest(player, NAME, 1);

        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(component, 1L));
        assertThat(bag.chanceOf(component)).isEqualTo(0.311);
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void breakers_shouldBeAssembled_andTheQuestOfferedAgain() {
        play.click(player, JERIAN, "32302-03.htm");
        play.click(player, JERIAN, "32302-04.htm");
        play.click(player, JERIAN, "32302-05.html");
        play.talk(player, JERIAN);
        for (int monster = COSMIC_SCOUT; monster < (COSMIC_SCOUT + 4); monster++) {
            assertThat(step()).isEqualTo(1);
            play.kill(player, monster);
        }
        assertThat(step()).isEqualTo(2);

        play.talk(player, JERIAN);
        play.click(player, JERIAN, "32302-08.html");
        play.click(player, JERIAN, "32302-08.html");
        play.talk(player, JERIAN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32302-03.htm",
                        "32302-04.htm",
                        "32302-05.html",
                        "32302-06.html",
                        "32302-07.html",
                        "32302-08.html",
                        "32302-01.htm");
        assertThat(bag.count(player, 15515)).isOne();
        assertThat(bag.count(player, 15516)).isOne();
    }

    @ParameterizedTest(name = "without the component {0}")
    @CsvSource({"15517, 22373", "15518, 22374", "15519, 22375", "15520, 22376"})
    void lostComponent_shouldBeFoundAgain_beforeTheBreakersAreMade(int lost, int monster) {
        play.startQuest(player, NAME, 2);
        haveAllComponents();
        bag.takeAll(player, lost);

        play.talk(player, JERIAN);
        play.click(player, JERIAN, "32302-08.html");
        assertThat(bag.content()).hasSize(3);
        play.kill(player, monster);
        play.talk(player, JERIAN);

        assertThat(play.pagesOf(player)).containsExactly("32302-06.html", "noquest.htm", "32302-07.html");
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void breakers_shouldNotBeMade_forWhoHasFallenBelowLevel82() {
        play.startQuest(player, NAME, 2);
        haveAllComponents();
        when(player.getLevel()).thenReturn(81);

        play.click(player, JERIAN, "32302-08.html");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).hasSize(4);
    }

    @Test
    void component_shouldGoToThePartyMemberWhoStillNeedsIt() {
        final Player killer = play.player();
        final Player stranger = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, stranger, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(killer, NAME, 1);
        play.startQuest(player, NAME, 1);
        doReturn(true).when(bag).has(killer, FIRST_COMPONENT);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, COSMIC_SCOUT);
            bag.takeAll(player, FIRST_COMPONENT);
        }

        verifyCollected(player, 10);
        verifyCollected(killer, 0);
        verifyCollected(stranger, 0);
    }

    private void verifyCollected(Player by, int times) {
        verify(bag, times == 0 ? never() : times(times))
                .collect(eq(by), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    private void haveAllComponents() {
        for (int component = FIRST_COMPONENT; component <= LAST_COMPONENT; component++) {
            bag.with(component, 1);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
