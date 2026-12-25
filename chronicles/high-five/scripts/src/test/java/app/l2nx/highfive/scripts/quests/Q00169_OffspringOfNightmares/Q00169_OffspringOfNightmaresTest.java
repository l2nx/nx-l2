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
package app.l2nx.highfive.scripts.quests.Q00169_OffspringOfNightmares;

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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00169_OffspringOfNightmaresTest {
    private static final String NAME = "Q00169_OffspringOfNightmares";
    private static final int VLASTY = 30145;
    private static final int HORROR = 20105;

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
        play = new ScriptPlay(new Q00169_OffspringOfNightmares(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 15, 30145-00.htm", "DARK_ELF, 14, 30145-01.htm", "DARK_ELF, 15, 30145-02.htm"})
    void vlasty_shouldAskDarkElves_fromLevel15(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, VLASTY);

        assertThat(lastPage()).isEqualTo(page);
    }

    @ParameterizedTest(name = "the horror {0}")
    @ValueSource(ints = {20025, 20105})
    void horror_shouldGiveThePerfectSkull_thenCrackedOnes(int horror) {
        play.startQuest(player, NAME, 1);

        play.kill(player, horror);
        assertThat(bag.content()).isEqualTo(Map.of(1031, 1L));
        assertThat(bag.chanceOf(1031)).isEqualTo(0.2);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        play.kill(player, horror);
        play.kill(player, horror);

        assertThat(bag.content()).isEqualTo(Map.of(1031, 1L, 1030, 2L));
        assertThat(bag.chanceOf(1030)).isEqualTo(0.5);
    }

    @ParameterizedTest(name = "{0} cracked skulls")
    @CsvSource({"0, 17030", "3, 17060"})
    void skulls_shouldBePaidOnce(int cracked, long adena) {
        play.startQuest(player, NAME, 2);
        bag.with(1031, 1);
        if (cracked > 0) {
            bag.with(1030, cracked);
        }

        play.click(player, VLASTY, "30145-07.html");
        play.click(player, VLASTY, "30145-07.html");
        play.talk(player, VLASTY);

        assertThat(play.pagesOf(player)).containsExactly("30145-07.html", "alreadycompleted.htm");
        assertThat(bag.count(player, 31)).isOne();
        assertThat(bag.count(player, 57)).isEqualTo(adena);
        verify(quests).rewardExperience(player, 17475, 818);
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 10_000_000, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void lostSkull_shouldBeWonAgain_beforeThePay() {
        play.startQuest(player, NAME, 2);
        play.talk(player, VLASTY);
        assertThat(lastPage()).isEqualTo("30145-04.html");
        bag.with(1030, 1);
        play.talk(player, VLASTY);
        assertThat(lastPage()).isEqualTo("30145-05.html");
        play.click(player, VLASTY, "30145-07.html");
        assertThat(lastPage()).isEqualTo("noquest.htm");

        play.kill(player, HORROR);
        play.talk(player, VLASTY);

        assertThat(lastPage()).isEqualTo("30145-06.html");
        assertThat(bag.count(player, 31)).isZero();
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
