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
package app.l2nx.highfive.scripts.quests.Q00101_SwordOfSolidarity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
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
class Q00101_SwordOfSolidarityTest {
    private static final String NAME = "Q00101_SwordOfSolidarity";
    private static final int ROIEN = 30008;
    private static final int ALTRAN = 30283;
    private static final int ORC = 20361;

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
        play = new ScriptPlay(new Q00101_SwordOfSolidarity(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 9, 30008-01.htm", "HUMAN, 8, 30008-08.htm", "HUMAN, 9, 30008-02.htm"})
    void roien_shouldAskHumans_fromLevel9(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ROIEN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the orc {0}")
    @ValueSource(ints = {20361, 20362})
    void orc_shouldGiveBothPieces_oneByOne(int orc) {
        play.startQuest(player, NAME, 2);

        play.kill(player, orc);
        assertThat(bag.content()).isEqualTo(Map.of(741, 1L));
        assertThat(step()).isEqualTo(2);
        play.kill(player, orc);
        play.kill(player, orc);

        assertThat(bag.content()).isEqualTo(Map.of(741, 1L, 740, 1L));
        assertThat(bag.chanceOf(741)).isEqualTo(0.2);
        assertThat(bag.chanceOf(740)).isEqualTo(0.2);
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "level {0}, mage {1}: {2} beginner shots")
    @CsvSource({"24, false, 7000", "25, false, 0", "24, true, 0"})
    void sword_shouldBeCarriedThrough_andPaidOnce(int level, boolean mage, long shots) {
        when(player.getRace()).thenReturn(Race.HUMAN);
        when(player.getLevel()).thenReturn(level);
        when(player.isMageClass()).thenReturn(mage);
        play.click(player, ROIEN, "30008-04.htm");
        play.click(player, ALTRAN, "30283-02.html");
        play.click(player, ALTRAN, "30283-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(937, 1L));
        play.kill(player, ORC);
        play.kill(player, ORC);
        play.talk(player, ALTRAN);
        play.talk(player, ALTRAN);
        assertThat(bag.content()).isEqualTo(Map.of(742, 1L));
        play.talk(player, ROIEN);
        play.talk(player, ROIEN);
        assertThat(bag.content()).isEqualTo(Map.of(739, 1L));

        play.click(player, ALTRAN, "30283-07.html");
        play.click(player, ALTRAN, "30283-07.html");

        assertThat(bag.count(player, 738)).isOne();
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        assertThat(bag.count(player, 4416)).isEqualTo(10);
        assertThat(bag.count(player, 5789)).isEqualTo(shots);
        assertThat(bag.count(player, 57)).isEqualTo(10981);
        verify(quests).rewardExperience(player, 25747, 2171);
        verify(player, shots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_026"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "without the piece {0}")
    @CsvSource({"740, 741", "741, 740"})
    void lostPiece_shouldBeFoundAgain_beforeAltranTakesTheBlade(int lost, int held) {
        play.startQuest(player, NAME, 3);
        bag.with(held, 1);
        play.talk(player, ALTRAN);
        assertThat(step()).isEqualTo(3);

        play.kill(player, ORC);
        play.talk(player, ALTRAN);

        assertThat(bag.content()).isEqualTo(Map.of(742, 1L));
        assertThat(bag.chanceOf(lost)).isEqualTo(0.2);
        assertThat(play.pagesOf(player)).containsExactly("30283-08.html", "30283-04.html");
    }

    @ParameterizedTest(name = "at step {0} without the item {2}")
    @CsvSource({"1, 30283-02.html, 796", "5, 30283-07.html, 739"})
    void altran_shouldHaveNothingToSay_withoutTheItem(int step, String link, int item) {
        play.startQuest(player, NAME, step);

        play.talk(player, ALTRAN);
        play.click(player, ALTRAN, link);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "noquest.htm");
        assertThat(bag.count(player, item)).isZero();
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void lostHandle_shouldBeGivenAgain_byRoien() {
        play.startQuest(player, NAME, 5);

        play.talk(player, ROIEN);

        assertThat(bag.content()).isEqualTo(Map.of(739, 1L));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
