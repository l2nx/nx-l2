/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00603_DaimonTheWhiteEyedPart1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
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
import app.l2nx.highfive.managers.ScriptManager;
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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00603_DaimonTheWhiteEyedPart1Test {
    private static final String NAME = "Q00603_DaimonTheWhiteEyedPart1";
    private static final int EYE_OF_ARGOS = 31683;
    private static final List<Integer> TABLETS = List.of(31548, 31549, 31550, 31551, 31552);
    private static final int GRENDEL_SLAVE = 21304;
    private static final int SPIRIT = 7190;
    private static final int BROKEN_CRYSTAL = 7191;
    private static final int UNFINISHED_CRYSTAL = 7192;

    private final Bag bag = spy(new Bag());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00603_DaimonTheWhiteEyedPart1(new Quests(), bag));
        player = play.player();
        when(player.getLevel()).thenReturn(73);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"72, 31683-02.html, 31683-02.html", "73, 31683-01.htm, 31683-03.htm"})
    void eye_shouldTryTheTraveler_fromLevel73(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, EYE_OF_ARGOS);
        play.click(player, EYE_OF_ARGOS, "31683-03.htm");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    /** Each tablet counts once, however often it is read, and in any order. */
    @Test
    void tablets_shouldEachBeReadOnce() {
        play.click(player, EYE_OF_ARGOS, "31683-03.htm");
        int step = 1;
        for (int tablet : TABLETS.reversed()) {
            play.talk(player, EYE_OF_ARGOS);
            play.talk(player, tablet);
            play.click(player, tablet, tablet + "-02.html");
            play.click(player, tablet, tablet + "-02.html");
            play.talk(player, tablet);
            step++;

            assertHeldAt(step, Map.of(BROKEN_CRYSTAL, step - 1L));
            assertThat(play.pagesOf(player))
                    .endsWith(tablet + "-03.html")
                    .containsSubsequence(
                            "31683-04.html", tablet + "-01.html", tablet + "-02.html", tablet + "-03.html");
        }
        assertThat(step).isEqualTo(6);
    }

    @Test
    void crystals_shouldBecomeTheHunt_once() {
        play.startQuest(player, NAME, 6);
        bag.with(BROKEN_CRYSTAL, 5);

        play.talk(player, EYE_OF_ARGOS);
        play.click(player, EYE_OF_ARGOS, "31683-06.html");
        play.click(player, EYE_OF_ARGOS, "31683-06.html");
        play.talk(player, EYE_OF_ARGOS);

        assertHeldAt(7, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("31683-05.html", "31683-06.html", "31683-07.html");
    }

    @Test
    void lostCrystal_shouldNotLockTheQuest() {
        play.startQuest(player, NAME, 6);
        bag.with(BROKEN_CRYSTAL, 4);

        play.click(player, EYE_OF_ARGOS, "31683-06.html");

        assertHeldAt(7, Map.of());
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {6, 7, 8})
    void tablets_shouldSayThatTheyAreRead_afterwards(int step) {
        play.startQuest(player, NAME, step);

        TABLETS.forEach(tablet -> play.talk(player, tablet));

        assertThat(play.pagesOf(player))
                .containsExactly("31548-03.html", "31549-03.html", "31550-03.html", "31551-03.html", "31552-03.html");
    }

    @ParameterizedTest(name = "{0} with the chance {1}")
    @CsvSource({"21297, 0.5", "21299, 0.519", "21304, 0.673"})
    void spirit_shouldComeWithTheChanceOfItsMonster(int monster, double chance) {
        play.startQuest(player, NAME, 7);

        play.kill(player, monster);

        assertHeldAt(7, Map.of(SPIRIT, 1L));
        assertThat(bag.chanceOf(SPIRIT)).isEqualTo(chance);
    }

    @Test
    void hunt_shouldEndWithTheTwoHundredthSpirit() {
        play.startQuest(player, NAME, 7);
        bag.with(SPIRIT, 198);

        play.kill(player, GRENDEL_SLAVE);
        assertHeldAt(7, Map.of(SPIRIT, 199L));
        play.kill(player, GRENDEL_SLAVE);

        assertHeldAt(8, Map.of(SPIRIT, 200L));
    }

    @Test
    void lostSpirit_shouldBeHuntedAgain() {
        play.startQuest(player, NAME, 8);
        bag.with(SPIRIT, 199);

        play.click(player, EYE_OF_ARGOS, "31683-10.html");
        assertHeldAt(8, Map.of(SPIRIT, 199L));
        play.kill(player, GRENDEL_SLAVE);
        play.click(player, EYE_OF_ARGOS, "31683-10.html");

        assertThat(play.pagesOf(player)).containsExactly("31683-11.html", "31683-10.html");
        assertThat(bag.content()).containsEntry(UNFINISHED_CRYSTAL, 1L);
    }

    @Test
    void spirits_shouldBePaidForOnce_andTheQuestBeOfferedAgain() {
        play.startQuest(player, NAME, 8);
        bag.with(SPIRIT, 200);

        play.talk(player, EYE_OF_ARGOS);
        play.click(player, EYE_OF_ARGOS, "31683-10.html");
        play.click(player, EYE_OF_ARGOS, "31683-10.html");
        play.talk(player, EYE_OF_ARGOS);

        assertThat(bag.content()).containsEntry(UNFINISHED_CRYSTAL, 1L);
        assertThat(play.pagesOf(player)).containsExactly("31683-08.html", "31683-10.html", "31683-01.htm");
    }

    /** A stranger of the party strikes last, and one member has enough. */
    @Test
    void spirit_shouldGoToTheMemberWhoStillNeedsIt() {
        final Player stranger = play.player();
        final Player done = play.player();
        formAParty(stranger, done, player);
        play.startQuest(done, NAME, 8);
        play.startQuest(player, NAME, 7);
        doReturn(200L).when(bag).count(done, SPIRIT);

        for (int kill = 0; kill < 20; kill++) {
            play.kill(stranger, GRENDEL_SLAVE);
        }

        verify(bag, times(20)).collect(eq(player), any(), eq(SPIRIT), eq(1L), eq(1L), eq(200L), anyDouble(), eq(true));
        verify(bag, never())
                .collect(eq(done), any(), eq(SPIRIT), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    /** Who was among the tablets before the quest was rewritten has the step and nothing that tells which are read. */
    @Test
    void tablets_shouldLeadOn_fromAnOldStep() {
        play.startQuest(player, NAME, 4);

        play.click(player, 31548, "31548-02.html");
        play.click(player, 31549, "31549-02.html");
        play.click(player, 31550, "31550-02.html");

        assertHeldAt(6, Map.of(BROKEN_CRYSTAL, 2L));
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(SPIRIT, BROKEN_CRYSTAL);
    }

    private static void formAParty(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }

    private void assertHeldAt(int step, Map<Integer, Long> items) {
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(bag.content()).isEqualTo(items);
    }
}
