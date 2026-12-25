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
package app.l2nx.highfive.scripts.quests.Q00001_LettersOfLove;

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
class Q00001_LettersOfLoveTest {
    private static final int DARIN = 30048;
    private static final int ROXXY = 30006;
    private static final int BAULRO = 30033;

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
        play = new ScriptPlay(new Q00001_LettersOfLove(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"1, 30048-01.html", "2, 30048-02.html"})
    void darin_shouldAsk_fromLevel2(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, DARIN);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void theOthers_shouldNotOfferTheQuestOfDarin() {
        when(player.getLevel()).thenReturn(2);

        play.talk(player, ROXXY);
        play.talk(player, BAULRO);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "noquest.htm");
    }

    @Test
    void letters_shouldBeCarriedOnce_andPaidAtTheEnd() {
        when(player.getLevel()).thenReturn(2);
        play.click(player, DARIN, "30048-06.htm");
        assertThat(bag.content()).isEqualTo(Map.of(687, 1L));

        play.talk(player, ROXXY);
        play.talk(player, ROXXY);
        assertThat(bag.content()).isEqualTo(Map.of(688, 1L));
        play.talk(player, DARIN);
        play.talk(player, DARIN);
        assertThat(bag.content()).isEqualTo(Map.of(1079, 1L));
        play.talk(player, BAULRO);
        play.talk(player, BAULRO);
        assertThat(bag.content()).isEqualTo(Map.of(1080, 1L));
        play.talk(player, DARIN);
        play.talk(player, DARIN);

        assertThat(bag.count(player, 906)).isOne();
        assertThat(bag.count(player, 57)).isEqualTo(2466);
        verify(quests).rewardExperience(player, 5672, 446);
        guide.verify(() ->
                NewbieGuide.finishErrand(player, 1, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
        assertThat(lastPage()).isEqualTo("alreadycompleted.htm");
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
