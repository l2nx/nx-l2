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
package app.l2nx.highfive.scripts.quests.Q00005_MinersFavor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00005_MinersFavorTest {
    private static final String NAME = "Q00005_MinersFavor";
    private static final int BOLTER = 30554;
    private static final int SHARI = 30517;
    private static final int GARITA = 30518;
    private static final int REED = 30520;
    private static final int BRUNON = 30526;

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
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00005_MinersFavor(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"1, 30554-01.html", "2, 30554-02.htm"})
    void bolter_shouldAsk_fromLevel2(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, BOLTER);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "without the supply of {0}")
    @ValueSource(ints = {30517, 30518, 30520, 30526})
    void supplies_shouldAllBeNeeded(int last) {
        startQuest();
        for (int seller : new int[] {SHARI, GARITA, REED, BRUNON}) {
            if (seller != last) {
                visit(seller);
            }
        }
        assertThat(step()).isEqualTo(1);

        visit(last);

        assertThat(step()).isEqualTo(2);
    }

    @Test
    void socksAndPick_shouldBeGivenAgain_whenLost() {
        startQuest();
        bag.take(player, 1552, 1);
        play.talk(player, BOLTER);
        assertThat(bag.count(player, 1552)).isOne();

        visit(BRUNON);
        bag.take(player, 1549, 1);
        visit(SHARI);
        visit(GARITA);
        visit(REED);
        play.talk(player, BOLTER);
        assertThat(bag.count(player, 1552)).isZero();
        assertThat(step()).isEqualTo(1);
        play.talk(player, BRUNON);

        assertThat(bag.count(player, 1549)).isOne();
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void bolter_shouldPayOnce_forTheSupplies() {
        startQuest();
        visit(SHARI);
        visit(SHARI);
        visit(GARITA);
        visit(REED);
        visit(BRUNON);
        visit(BRUNON);
        assertThat(bag.count(player, 1550)).isOne();
        assertThat(bag.count(player, 1549)).isOne();

        play.talk(player, BOLTER);
        play.talk(player, BOLTER);

        assertThat(bag.count(player, 906)).isOne();
        assertThat(bag.count(player, 57)).isEqualTo(2466);
        verify(quests).rewardExperience(player, 5672, 446);
        guide.verify(() ->
                NewbieGuide.finishErrand(player, 1, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    private void startQuest() {
        when(player.getLevel()).thenReturn(2);
        play.click(player, BOLTER, "30554-03.htm");
    }

    private void visit(int seller) {
        play.talk(player, seller);
        if (seller == BRUNON) {
            play.click(player, BRUNON, "30526-02.html");
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
