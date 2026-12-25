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
package app.l2nx.highfive.scripts.quests.Q00281_HeadForTheHills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.Map;
import java.util.random.RandomGenerator;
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
class Q00281_HeadForTheHillsTest {
    private static final String NAME = "Q00281_HeadForTheHills";
    private static final int MERCELA = 32173;
    private static final int GOBLIN = 22234;
    private static final int CLAWS = 9796;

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
        play = new ScriptPlay(new Q00281_HeadForTheHills(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"5, 32173-02.htm", "6, 32173-01.htm"})
    void mercela_shouldAsk_fromLevel6(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, MERCELA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"22234, 0.391", "22235, 0.451", "22236, 0.651", "22237, 0.721", "22238, 0.921", "22239, 0.991"})
    void monster_shouldGiveAClaw_withItsChance(int monster, double chance) {
        play.startQuest(player, NAME, 1);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(CLAWS, 1L));
        assertThat(bag.chanceOf(CLAWS)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "{0} claws")
    @CsvSource({"1, 23", "9, 207", "10, 630"})
    void claws_shouldBeSoldOnce(int claws, long adena) {
        play.startQuest(player, NAME, 1);
        bag.with(CLAWS, claws);

        play.talk(player, MERCELA);
        play.click(player, MERCELA, "32173-06.html");
        play.click(player, MERCELA, "32173-06.html");
        play.talk(player, MERCELA);

        assertThat(play.pagesOf(player))
                .containsExactly("32173-05.html", "32173-06.html", "32173-07.html", "32173-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
    }

    @ParameterizedTest(name = "the rolls {0} and {1}")
    @CsvSource({
        "359, 0, 115",
        "0, 1, 876",
        "0, 2, 907",
        "0, 3, 22",
        "0, 4, 428",
        "0, 5, 1100",
        "0, 6, 29",
        "0, 7, 463",
        "0, 8, 1103",
        "360, 0, 736"
    })
    void fiftyClaws_shouldBuyOneItem(int roll, int piece, int item) {
        play.startQuest(player, NAME, 1);
        bag.with(CLAWS, 51);
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(1000)).thenReturn(roll);
        when(random.nextInt(9)).thenReturn(piece);

        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.click(player, MERCELA, "32173-11.html");
            play.click(player, MERCELA, "32173-11.html");
        }

        assertThat(play.pagesOf(player)).containsExactly("32173-11.html", "32173-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(CLAWS, 1L, item, 1L));
    }

    @ParameterizedTest(name = "mage {0} at {1}")
    @CsvSource({
        "false, 32173-06.html, 5789, 6000, tutorial_voice_026",
        "true, 32173-06.html, 5790, 3000, tutorial_voice_027",
        "false, 32173-11.html, 5789, 6000, tutorial_voice_026",
        "true, 32173-11.html, 5790, 3000, tutorial_voice_027"
    })
    void firstPay_shouldComeWithShots(boolean mage, String link, int shots, long count, String voice) {
        when(player.isMageClass()).thenReturn(mage);
        guide.when(() -> NewbieGuide.takesTheFirstShots(player)).thenReturn(true);
        play.startQuest(player, NAME, 1);
        bag.with(CLAWS, 50);

        play.click(player, MERCELA, link);

        assertThat(bag.count(player, shots)).isEqualTo(count);
        verify(player).tell(new SoundPlayed(voice));
        guide.verify(() -> NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(6);
        play.click(player, MERCELA, "32173-03.htm");
        play.click(player, MERCELA, "32173-08.html");

        play.click(player, MERCELA, "32173-09.html");
        play.talk(player, MERCELA);

        assertThat(play.pagesOf(player))
                .containsExactly("32173-03.htm", "32173-08.html", "32173-09.html", "32173-01.htm");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getLevel()).thenReturn(6);
        play.talk(player, MERCELA);

        play.kill(player, GOBLIN);

        assertThat(bag.content()).isEmpty();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
