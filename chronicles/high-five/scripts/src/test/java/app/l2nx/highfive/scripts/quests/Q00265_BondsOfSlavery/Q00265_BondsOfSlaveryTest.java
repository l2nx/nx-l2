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
package app.l2nx.highfive.scripts.quests.Q00265_BondsOfSlavery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00265_BondsOfSlaveryTest {
    private static final String NAME = "Q00265_BondsOfSlavery";
    private static final int KRISTIN = 30357;
    private static final int IMP = 20004;
    private static final int SHACKLES = 1368;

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
        play = new ScriptPlay(new Q00265_BondsOfSlavery(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 6, 30357-01.html", "DARK_ELF, 5, 30357-02.html", "DARK_ELF, 6, 30357-03.htm"})
    void kristin_shouldAskDarkElves_fromLevel6(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, KRISTIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the imp {0}")
    @CsvSource({"20004, 0.5", "20005, 0.6"})
    void imp_shouldGiveAShackle_withItsChance(int imp, double chance) {
        play.startQuest(player, NAME, 1);

        play.kill(player, imp);

        assertThat(bag.content()).isEqualTo(Map.of(SHACKLES, 1L));
        assertThat(bag.chanceOf(SHACKLES)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "{0} shackles")
    @CsvSource({"1, 12", "9, 108", "10, 620"})
    void shackles_shouldBePaidOnce(int shackles, long adena) {
        play.startQuest(player, NAME, 1);
        bag.with(SHACKLES, shackles);

        play.talk(player, KRISTIN);
        play.talk(player, KRISTIN);

        assertThat(play.pagesOf(player)).containsExactly("30357-06.html", "30357-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
        guide.verify(() -> NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "mage {0}")
    @CsvSource({"false, 5789, 6000, tutorial_voice_026", "true, 5790, 3000, tutorial_voice_027"})
    void firstPay_shouldComeWithShots(boolean mage, int shots, long count, String voice) {
        when(player.isMageClass()).thenReturn(mage);
        guide.when(() -> NewbieGuide.takesTheFirstShots(player)).thenReturn(true);
        play.startQuest(player, NAME, 1);
        bag.with(SHACKLES, 1);

        play.talk(player, KRISTIN);

        assertThat(bag.content()).isEqualTo(Map.of(57, 12L, shots, count));
        verify(player).tell(new SoundPlayed(voice));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getRace()).thenReturn(Race.DARK_ELF);
        when(player.getLevel()).thenReturn(6);
        play.click(player, KRISTIN, "30357-04.htm");
        play.kill(player, IMP);
        play.click(player, KRISTIN, "30357-08.html");

        play.click(player, KRISTIN, "30357-07.html");
        play.talk(player, KRISTIN);

        assertThat(play.pagesOf(player))
                .containsExactly("30357-04.htm", "30357-08.html", "30357-07.html", "30357-03.htm");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getRace()).thenReturn(Race.DARK_ELF);
        when(player.getLevel()).thenReturn(6);
        play.talk(player, KRISTIN);

        play.kill(player, IMP);

        assertThat(bag.content()).isEmpty();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
