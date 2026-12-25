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
package app.l2nx.highfive.scripts.quests.Q00004_LongLiveThePaagrioLord;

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
class Q00004_LongLiveThePaagrioLordTest {
    private static final String NAME = "Q00004_LongLiveThePaagrioLord";
    private static final int NAKUSIN = 30578;
    private static final int[] TRIBES = {30566, 30587, 30585, 30559, 30560, 30562};
    private static final int[] GIFTS = {1541, 1546, 1542, 1545, 1544, 1543};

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
        play = new ScriptPlay(new Q00004_LongLiveThePaagrioLord(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 2, 30578-00.htm", "ORC, 1, 30578-01.htm", "ORC, 2, 30578-02.htm"})
    void nakusin_shouldAskOrcs_fromLevel2(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, NAKUSIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the tribe {0} comes last")
    @ValueSource(ints = {0, 1, 2, 3, 4, 5})
    void gifts_shouldAllBeNeeded_andAreGivenOnce(int last) {
        startQuest();
        for (int tribe = 0; tribe < TRIBES.length; tribe++) {
            if (tribe != last) {
                play.talk(player, TRIBES[tribe]);
                play.talk(player, TRIBES[tribe]);
                assertThat(bag.count(player, GIFTS[tribe])).isOne();
            }
        }
        assertThat(step()).isEqualTo(1);

        play.talk(player, TRIBES[last]);

        assertThat(bag.count(player, GIFTS[last])).isOne();
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void nakusin_shouldPayOnce_forAllGifts() {
        startQuest();
        for (int tribe : TRIBES) {
            play.talk(player, tribe);
        }

        play.talk(player, NAKUSIN);
        play.talk(player, NAKUSIN);

        assertThat(bag.count(player, 4)).isOne();
        assertThat(bag.count(player, 57)).isEqualTo(1850);
        verify(quests).rewardExperience(player, 4254, 335);
        guide.verify(() ->
                NewbieGuide.finishErrand(player, 1, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    private void startQuest() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(2);
        play.click(player, NAKUSIN, "30578-03.htm");
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
