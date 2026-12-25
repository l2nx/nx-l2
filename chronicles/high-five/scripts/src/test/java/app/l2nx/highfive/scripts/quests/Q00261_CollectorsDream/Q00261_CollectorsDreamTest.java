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
package app.l2nx.highfive.scripts.quests.Q00261_CollectorsDream;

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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00261_CollectorsDreamTest {
    private static final String NAME = "Q00261_CollectorsDream";
    private static final int ALSHUPES = 30222;
    private static final int SPIDER = 20308;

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
        play = new ScriptPlay(new Q00261_CollectorsDream(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"14, 30222-01.htm", "15, 30222-02.htm"})
    void alshupes_shouldAsk_fromLevel15(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ALSHUPES);

        assertThat(lastPage()).isEqualTo(page);
    }

    @ParameterizedTest(name = "the spider {0}")
    @ValueSource(ints = {20308, 20460, 20466})
    void spider_shouldAlwaysGiveALeg(int spider) {
        play.startQuest(player, NAME, 1);

        play.kill(player, spider);

        assertThat(bag.content()).isEqualTo(Map.of(1087, 1L));
        assertThat(bag.chanceOf(1087)).isEqualTo(1);
    }

    @Test
    void eightLegs_shouldBePaidOnce_andAskedForAgain() {
        when(player.getLevel()).thenReturn(15);
        play.click(player, ALSHUPES, "30222-03.htm");
        bag.with(1087, 6);
        play.kill(player, SPIDER);
        assertThat(play.stepOf(player, NAME)).isOne();
        play.kill(player, SPIDER);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.talk(player, ALSHUPES);
        play.talk(player, ALSHUPES);

        assertThat(play.pagesOf(player)).containsExactly("30222-03.htm", "30222-05.html", "30222-02.htm");
        assertThat(bag.count(player, 57)).isEqualTo(1000);
        verify(quests).rewardExperience(player, 2000, 0);
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 10_000_000, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void lostLeg_shouldBeWonAgain_beforeThePay() {
        play.startQuest(player, NAME, 2);
        bag.with(1087, 7);
        play.talk(player, ALSHUPES);
        assertThat(lastPage()).isEqualTo("30222-04.html");

        play.kill(player, SPIDER);
        play.talk(player, ALSHUPES);

        assertThat(lastPage()).isEqualTo("30222-05.html");
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
