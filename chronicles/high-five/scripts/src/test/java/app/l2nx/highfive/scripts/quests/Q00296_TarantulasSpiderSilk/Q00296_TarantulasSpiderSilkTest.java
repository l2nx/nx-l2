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
package app.l2nx.highfive.scripts.quests.Q00296_TarantulasSpiderSilk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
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
class Q00296_TarantulasSpiderSilkTest {
    private static final String NAME = "Q00296_TarantulasSpiderSilk";
    private static final int MION = 30519;
    private static final int NATHAN = 30548;
    private static final int TARANTULA = 20394;
    private static final int SILK = 1493;
    private static final int SPINNERETTE = 1494;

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
        play = new ScriptPlay(new Q00296_TarantulasSpiderSilk(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"14, 30519-01.htm", "15, 30519-02.htm"})
    void mion_shouldAsk_fromLevel15(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, MION);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the tarantula {0} with a roll of {1}")
    @CsvSource({
        "20394, 96, 1494",
        "20403, 96, 1494",
        "20508, 96, 1494",
        "20394, 95, 1493",
        "20403, 46, 1493",
        "20508, 46, 1493"
    })
    void tarantula_shouldGiveSilkOrASpinnerette_byTheRoll(int tarantula, int roll, int item) {
        play.startQuest(player, NAME, 1);

        killWithARoll(100, roll, tarantula);

        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
    }

    @Test
    void tarantula_shouldGiveNothing_withALowRoll() {
        play.startQuest(player, NAME, 1);

        killWithARoll(100, 45, TARANTULA);

        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "{0} spinnerettes, a roll of {1}")
    @CsvSource({"1, 0, 15", "2, 8, 46"})
    void nathan_shouldSpinTheSpinnerettes_once(int spinnerettes, int roll, long silk) {
        play.startQuest(player, NAME, 1);
        bag.with(SPINNERETTE, spinnerettes);
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(9)).thenReturn(roll);
        play.talk(player, NATHAN);

        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.click(player, NATHAN, "30548-03.html");
            play.click(player, NATHAN, "30548-03.html");
        }

        assertThat(play.pagesOf(player)).containsExactly("30548-01.html", "30548-03.html", "30548-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(SILK, silk));
    }

    @ParameterizedTest(name = "{0} skeins")
    @CsvSource({"1, 30", "9, 270", "10, 2300"})
    void silk_shouldBePaidOnce(int silk, long adena) {
        play.startQuest(player, NAME, 1);
        bag.with(SILK, silk);

        play.talk(player, MION);
        play.talk(player, MION);

        assertThat(play.pagesOf(player)).containsExactly("30519-05.html", "30519-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 10_000_000, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(15);
        play.click(player, MION, "30519-03.htm");
        play.click(player, MION, "30519-07.html");

        play.click(player, MION, "30519-06.html");
        play.talk(player, MION);

        assertThat(play.pagesOf(player))
                .containsExactly("30519-03.htm", "30519-07.html", "30519-06.html", "30519-02.htm");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getLevel()).thenReturn(15);
        play.talk(player, MION);

        play.kill(player, TARANTULA);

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

    private int step() {
        return play.stepOf(player, NAME);
    }
}
