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
package app.l2nx.highfive.scripts.quests.Q00002_WhatWomenWant;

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
import app.l2nx.highfive.entity.actor.enums.creature.Race;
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
class Q00002_WhatWomenWantTest {
    private static final int ARUJIEN = 30223;
    private static final int MIRABEL = 30146;
    private static final int HERBIEL = 30150;
    private static final int GREENIS = 30157;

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
        play = new ScriptPlay(new Q00002_WhatWomenWant(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ORC, 2, 30223-00.htm", "ELF, 1, 30223-01.html", "ELF, 2, 30223-02.htm", "HUMAN, 2, 30223-02.htm"})
    void arujien_shouldAskElvesAndHumans_fromLevel2(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ARUJIEN);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void theRefusal_shouldBePaidWithTheEarring() {
        comeToTheAnswer();
        play.click(player, ARUJIEN, "30223-08.html");
        play.click(player, ARUJIEN, "30223-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(689, 1L));
        play.talk(player, GREENIS);
        play.talk(player, GREENIS);
        assertThat(bag.content()).isEqualTo(Map.of(693, 1L));

        play.talk(player, ARUJIEN);
        play.talk(player, ARUJIEN);

        assertThat(lastPage()).isEqualTo("alreadycompleted.htm");
        assertThat(bag.count(player, 113)).isOne();
        assertThat(bag.count(player, 57)).isEqualTo(1850);
        verify(quests).rewardExperience(player, 4254, 335);
        guide.verify(() ->
                NewbieGuide.finishErrand(player, 1, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void givingUp_shouldPayBothSums_once() {
        comeToTheAnswer();

        play.click(player, ARUJIEN, "30223-09.html");
        play.click(player, ARUJIEN, "30223-09.html");

        assertThat(bag.count(player, 57)).isEqualTo(2300);
        assertThat(bag.count(player, 113)).isZero();
        verify(quests).rewardExperience(player, 4254, 335);
    }

    private void comeToTheAnswer() {
        when(player.getRace()).thenReturn(Race.ELF);
        when(player.getLevel()).thenReturn(2);
        play.click(player, ARUJIEN, "30223-04.htm");
        play.talk(player, MIRABEL);
        play.talk(player, MIRABEL);
        assertThat(bag.content()).isEqualTo(Map.of(1093, 1L));
        play.talk(player, HERBIEL);
        play.talk(player, HERBIEL);
        assertThat(bag.content()).isEqualTo(Map.of(1094, 1L));
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
