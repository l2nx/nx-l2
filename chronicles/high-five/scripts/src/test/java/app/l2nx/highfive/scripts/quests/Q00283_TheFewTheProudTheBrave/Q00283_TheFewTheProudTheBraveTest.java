/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00283_TheFewTheProudTheBrave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00283_TheFewTheProudTheBraveTest {
    private static final String NAME = "Q00283_TheFewTheProudTheBrave";
    private static final int PERWAN = 32133;
    private static final int SPIDER = 22244;
    private static final int CLAW = 9747;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private MockedStatic<Replication> replication;
    private MockedStatic<NewbieGuide> guide;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        guide = mockStatic(NewbieGuide.class);
        play = new ScriptPlay(new Q00283_TheFewTheProudTheBrave(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"14, 32133-02.htm", "15, 32133-01.htm"})
    void perwan_shouldAsk_fromLevel15(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, PERWAN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void spider_shouldGiveAClaw_withItsChance() {
        play.startQuest(player, NAME, 1);

        play.kill(player, SPIDER);

        assertThat(bag.content()).isEqualTo(Map.of(CLAW, 1L));
        assertThat(bag.chanceOf(CLAW)).isEqualTo(0.6);
    }

    @Test
    void claw_shouldGoToThePartyMemberWithTheQuest() {
        play.startQuest(player, NAME, 1);
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);

        play.kill(killer, SPIDER);

        verify(bag).collect(eq(player), any(), eq(CLAW), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(killer), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @ParameterizedTest(name = "{0} claws")
    @CsvSource({"1, 45", "9, 405", "10, 2637"})
    void claws_shouldBePaidOnce(int claws, long adena) {
        play.startQuest(player, NAME, 1);
        bag.with(CLAW, claws);

        play.talk(player, PERWAN);
        play.click(player, PERWAN, "32133-08.html");
        play.click(player, PERWAN, "32133-08.html");
        play.talk(player, PERWAN);

        assertThat(play.pagesOf(player))
                .containsExactly("32133-04.html", "32133-08.html", "32133-07.html", "32133-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 10_000_000, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(15);
        play.click(player, PERWAN, "32133-03.htm");
        play.click(player, PERWAN, "32133-06.html");

        play.click(player, PERWAN, "32133-09.html");
        play.talk(player, PERWAN);

        assertThat(play.pagesOf(player))
                .containsExactly("32133-03.htm", "32133-06.html", "32133-09.html", "32133-01.htm");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getLevel()).thenReturn(15);
        play.talk(player, PERWAN);

        play.kill(player, SPIDER);

        assertThat(bag.content()).isEmpty();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
