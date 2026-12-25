/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00132_MatrasCuriosity;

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
class Q00132_MatrasCuriosityTest {
    private static final String NAME = "Q00132_MatrasCuriosity";
    private static final int MATRAS = 32245;
    private static final int DEMON_PRINCE = 25540;
    private static final int RANKU = 25542;
    private static final int BLUEPRINT_RANKU = 9800;
    private static final int BLUEPRINT_PRINCE = 9801;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00132_MatrasCuriosity(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"75, 32245-02.htm", "76, 32245-01.htm"})
    void matras_shouldAskForHelp_fromLevel76(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, MATRAS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void blueprints_shouldBeBroughtToMatras_andPaidOnce() {
        when(player.getLevel()).thenReturn(76);
        play.click(player, MATRAS, "32245-03.htm");
        play.kill(player, DEMON_PRINCE);
        play.kill(player, DEMON_PRINCE);
        assertThat(bag.content()).isEqualTo(Map.of(BLUEPRINT_PRINCE, 1L));
        play.talk(player, MATRAS);
        assertThat(step()).isEqualTo(1);
        verify(quests).playFound(player);
        play.kill(player, RANKU);
        assertThat(step()).isEqualTo(2);

        play.talk(player, MATRAS);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(3);
        play.talk(player, MATRAS);
        play.click(player, MATRAS, "32245-07.htm");
        play.click(player, MATRAS, "32245-07.htm");
        play.talk(player, MATRAS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32245-03.htm",
                        "32245-04.htm",
                        "32245-05.htm",
                        "32245-06.htm",
                        "32245-07.htm",
                        "alreadycompleted.htm");
        assertThat(bag.content())
                .isEqualTo(Map.of(57, 65_884L, 10521, 1L, 10522, 1L, 10523, 1L, 10524, 1L, 10525, 1L, 10526, 1L));
        verify(quests).rewardExperience(player, 50_541, 5_094);
    }

    @ParameterizedTest(name = "the blueprint {0}")
    @CsvSource({"9800, 9801, 25542", "9801, 9800, 25540"})
    void lostBlueprint_shouldBeFoundAgain(int lost, int held, int raid) {
        play.startQuest(player, NAME, 2);
        bag.with(held, 1);

        play.talk(player, MATRAS);
        play.kill(player, raid);
        assertThat(bag.content()).isEqualTo(Map.of(held, 1L, lost, 1L));
        play.talk(player, MATRAS);

        assertThat(play.pagesOf(player)).containsExactly("32245-04.htm", "32245-05.htm");
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void blueprint_shouldGoToTheMemberWhoLacksIt() {
        final Player killer = play.player();
        final Player stranger = play.player();
        formAParty(killer, player, stranger);
        play.startQuest(killer, NAME, 1);
        play.startQuest(player, NAME, 1);
        doReturn(true).when(bag).has(killer, BLUEPRINT_PRINCE);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, DEMON_PRINCE);
            bag.takeAll(player, BLUEPRINT_PRINCE);
        }

        verify(bag, times(10)).give(player, BLUEPRINT_PRINCE, 1);
        verify(bag, never()).give(eq(killer), anyInt(), anyLong());
        verify(bag, never()).give(eq(stranger), anyInt(), anyLong());
    }

    @Test
    void blueprint_shouldNotReachAMemberFarAway() {
        final Player killer = play.player();
        formAParty(killer, player);
        play.startQuest(player, NAME, 1);
        when(player.getX()).thenReturn(50_000);

        play.kill(killer, RANKU);

        assertThat(bag.content()).isEmpty();
    }

    private static void formAParty(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
