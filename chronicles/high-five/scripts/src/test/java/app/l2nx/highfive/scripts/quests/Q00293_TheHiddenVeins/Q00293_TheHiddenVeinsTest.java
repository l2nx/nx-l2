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
package app.l2nx.highfive.scripts.quests.Q00293_TheHiddenVeins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00293_TheHiddenVeinsTest {
    private static final String NAME = "Q00293_TheHiddenVeins";
    private static final int FILAUR = 30535;
    private static final int CHICHIRIN = 30539;
    private static final int ORC = 20446;
    private static final int ORE = 1488;
    private static final int FRAGMENT = 1489;
    private static final int ORE_MAP = 1490;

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
        play = new ScriptPlay(new Q00293_TheHiddenVeins(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ORC, 6, 30535-01.htm", "DWARF, 5, 30535-02.htm", "DWARF, 6, 30535-03.htm"})
    void filaur_shouldAskDwarves_fromLevel6(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, FILAUR);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the orc {0} with a roll of {1}")
    @CsvSource({
        "20446, 50, 1488",
        "20447, 50, 1488",
        "20448, 50, 1488",
        "20446, 4, 1489",
        "20447, 4, 1489",
        "20448, 4, 1489"
    })
    void orc_shouldGiveOreOrAFragment_byTheRoll(int orc, int roll, int item) {
        play.startQuest(player, NAME, 1);

        killWithARoll(100, roll, orc);

        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
    }

    @ParameterizedTest(name = "a roll of {0}")
    @ValueSource(ints = {5, 49})
    void orc_shouldGiveNothing_betweenTheTwo(int roll) {
        play.startQuest(player, NAME, 1);

        killWithARoll(100, roll, ORC);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void fourFragments_shouldMakeAMap_asOftenAsThereAreFour() {
        play.startQuest(player, NAME, 1);
        bag.with(FRAGMENT, 3);
        play.talk(player, CHICHIRIN);
        play.click(player, CHICHIRIN, "30539-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 3L));
        bag.with(FRAGMENT, 5);

        play.click(player, CHICHIRIN, "30539-03.html");
        play.click(player, CHICHIRIN, "30539-03.html");
        play.click(player, CHICHIRIN, "30539-03.html");

        assertThat(bag.content()).isEqualTo(Map.of(ORE_MAP, 2L));
        assertThat(play.pagesOf(player))
                .containsExactly("30539-01.html", "30539-02.html", "30539-03.html", "30539-03.html", "30539-02.html");
    }

    @ParameterizedTest(name = "{0} ores, {1} maps")
    @CsvSource({
        "1, 0, 5, 30535-06.html",
        "9, 0, 45, 30535-06.html",
        "10, 0, 2050, 30535-06.html",
        "0, 1, 500, 30535-09.html",
        "9, 1, 2545, 30535-10.html"
    })
    void finds_shouldBePaidOnce(int ores, int maps, long adena, String page) {
        play.startQuest(player, NAME, 1);
        hold(ORE, ores);
        hold(ORE_MAP, maps);
        bag.with(FRAGMENT, 1);

        play.talk(player, FILAUR);
        play.talk(player, FILAUR);

        assertThat(play.pagesOf(player)).containsExactly(page, "30535-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena, FRAGMENT, 1L));
        guide.verify(() -> NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "mage {0}: {1} shots")
    @CsvSource({"false, 6000", "true, 0"})
    void firstPay_shouldComeWithShots_forAFighterOnly(boolean mage, long shots) {
        when(player.isMageClass()).thenReturn(mage);
        guide.when(() -> NewbieGuide.takesTheFirstShots(player)).thenReturn(true);
        play.startQuest(player, NAME, 1);
        bag.with(ORE, 1);

        play.talk(player, FILAUR);

        assertThat(bag.count(player, 5789)).isEqualTo(shots);
        verify(player, times(shots > 0 ? 1 : 0)).tell(new SoundPlayed("tutorial_voice_026"));
        guide.verify(() -> NewbieGuide.takesTheFirstShots(player));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getRace()).thenReturn(Race.DWARF);
        when(player.getLevel()).thenReturn(6);
        play.click(player, FILAUR, "30535-04.htm");
        play.click(player, FILAUR, "30535-08.html");

        play.click(player, FILAUR, "30535-07.html");
        play.talk(player, FILAUR);

        assertThat(play.pagesOf(player))
                .containsExactly("30535-04.htm", "30535-08.html", "30535-07.html", "30535-03.htm");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getRace()).thenReturn(Race.DWARF);
        when(player.getLevel()).thenReturn(6);
        play.talk(player, FILAUR);

        play.kill(player, ORC);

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
