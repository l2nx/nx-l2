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
package app.l2nx.highfive.scripts.quests.Q00273_InvadersOfTheHolyLand;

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
import app.l2nx.highfive.entity.actor.enums.creature.Race;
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
class Q00273_InvadersOfTheHolyLandTest {
    private static final String NAME = "Q00273_InvadersOfTheHolyLand";
    private static final int VARKEES = 30566;
    private static final int IMP = 20311;
    private static final int BLACK = 1475;
    private static final int RED = 1476;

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
        play = new ScriptPlay(new Q00273_InvadersOfTheHolyLand(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 6, 30566-01.htm", "ORC, 5, 30566-02.htm", "ORC, 6, 30566-03.htm"})
    void varkees_shouldAskOrcs_fromLevel6(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, VARKEES);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the imp {0} with a roll of {1}")
    @CsvSource({
        "20311, 90, 1475",
        "20311, 91, 1476",
        "20312, 87, 1475",
        "20312, 88, 1476",
        "20313, 77, 1475",
        "20313, 78, 1476"
    })
    void imp_shouldGiveOneStone_byTheRoll(int imp, int roll, int stone) {
        play.startQuest(player, NAME, 1);

        killWithARoll(100, roll, imp);

        assertThat(bag.content()).isEqualTo(Map.of(stone, 1L));
    }

    @ParameterizedTest(name = "{0} black, {1} red")
    @CsvSource({
        "1, 0, 3, 30566-06.html",
        "9, 0, 27, 30566-06.html",
        "10, 0, 1530, 30566-06.html",
        "0, 1, 10, 30566-07.html",
        "8, 1, 34, 30566-07.html",
        "9, 1, 1837, 30566-07.html"
    })
    void stones_shouldBePaidOnce(int black, int red, long adena, String page) {
        play.startQuest(player, NAME, 1);
        hold(BLACK, black);
        hold(RED, red);

        play.talk(player, VARKEES);
        play.talk(player, VARKEES);

        assertThat(play.pagesOf(player)).containsExactly(page, "30566-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
        guide.verify(() -> NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void firstPay_shouldComeWithSoulshots_alsoForAMystic() {
        when(player.isMageClass()).thenReturn(true);
        guide.when(() -> NewbieGuide.takesTheFirstShots(player)).thenReturn(true);
        play.startQuest(player, NAME, 1);
        bag.with(BLACK, 1);

        play.talk(player, VARKEES);

        assertThat(bag.content()).isEqualTo(Map.of(57, 3L, 5789, 6000L));
        verify(player).tell(new SoundPlayed("tutorial_voice_026"));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(6);
        play.click(player, VARKEES, "30566-04.htm");
        play.click(player, VARKEES, "30566-09.html");

        play.click(player, VARKEES, "30566-08.html");
        play.talk(player, VARKEES);

        assertThat(play.pagesOf(player))
                .containsExactly("30566-04.htm", "30566-09.html", "30566-08.html", "30566-03.htm");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(6);
        play.talk(player, VARKEES);

        play.kill(player, IMP);

        assertThat(bag.content()).isEmpty();
    }

    private void killWithARoll(int bound, int roll, int monster) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(bound)).thenReturn(roll);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.kill(player, monster);
        }
    }

    private void hold(int item, long count) {
        if (count > 0) {
            bag.with(item, count);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
