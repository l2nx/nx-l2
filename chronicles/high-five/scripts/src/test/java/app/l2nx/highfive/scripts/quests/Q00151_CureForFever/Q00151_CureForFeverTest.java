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
package app.l2nx.highfive.scripts.quests.Q00151_CureForFever;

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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00151_CureForFeverTest {
    private static final String NAME = "Q00151_CureForFever";
    private static final int ELLIAS = 30050;
    private static final int YOHANES = 30032;
    private static final int SPIDER = 20103;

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
        play = new ScriptPlay(new Q00151_CureForFever(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"14, 30050-01.htm", "15, 30050-02.htm"})
    void ellias_shouldAsk_fromLevel15(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ELLIAS);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void medicine_shouldBeCarriedThrough_andPaidOnce() {
        when(player.getLevel()).thenReturn(15);
        play.click(player, ELLIAS, "30050-03.htm");
        play.kill(player, SPIDER);
        assertThat(step()).isEqualTo(2);
        play.talk(player, ELLIAS);
        play.talk(player, YOHANES);
        play.talk(player, YOHANES);
        assertThat(bag.content()).isEqualTo(Map.of(704, 1L));

        play.talk(player, ELLIAS);
        play.talk(player, ELLIAS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30050-03.htm",
                        "30050-05.html",
                        "30032-01.html",
                        "30032-02.html",
                        "30050-06.html",
                        "alreadycompleted.htm");
        assertThat(bag.count(player, 102)).isOne();
        verify(quests).rewardExperience(player, 13106, 613);
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 10_000_000, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "the spider {0} at step {1}")
    @CsvSource({"20103, 1", "20106, 1", "20108, 1", "20103, 2"})
    void spider_shouldGiveTheSac_oneTimeInFive(int spider, int atStep) {
        play.startQuest(player, NAME, atStep);

        play.kill(player, spider);

        assertThat(bag.content()).isEqualTo(Map.of(703, 1L));
        assertThat(bag.chanceOf(703)).isEqualTo(0.2);
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void spider_shouldGiveNothing_toAStranger() {
        play.kill(player, SPIDER);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void lostMedicine_shouldBeGivenAgain_byYohanes() {
        play.startQuest(player, NAME, 3);

        play.talk(player, YOHANES);

        assertThat(bag.content()).isEqualTo(Map.of(704, 1L));
        assertThat(lastPage()).isEqualTo("30032-02.html");
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
