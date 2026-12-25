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
package app.l2nx.highfive.scripts.quests.Q00250_WatchWhatYouEat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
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
class Q00250_WatchWhatYouEatTest {
    private static final String NAME = "Q00250_WatchWhatYouEat";
    private static final int SALLY = 32743;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00250_WatchWhatYouEat(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"81, 32743-00.htm", "82, 32743-01.htm"})
    void sally_shouldAsk_fromLevel82(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, SALLY);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void plants_shouldBeGatheredAndPaidOnce() {
        when(player.getLevel()).thenReturn(82);
        play.click(player, SALLY, "32743-02.htm");
        play.click(player, SALLY, "32743-03.htm");
        play.kill(player, 18864);
        play.kill(player, 18864);
        play.kill(player, 18865);
        assertThat(play.stepOf(player, NAME)).isOne();
        verify(quests, times(2)).playFound(player);
        play.kill(player, 18868);
        assertThat(bag.content()).isEqualTo(Map.of(15493, 1L, 15494, 1L, 15495, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.talk(player, SALLY);
        assertThat(bag.content()).isEmpty();
        play.talk(player, SALLY);
        play.click(player, SALLY, "32743-07.htm");
        play.click(player, SALLY, "32743-end.htm");
        play.click(player, SALLY, "32743-end.htm");
        play.talk(player, SALLY);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32743-02.htm",
                        "32743-03.htm",
                        "32743-05.htm",
                        "32743-06.htm",
                        "32743-07.htm",
                        "32743-end.htm",
                        "32743-done.htm");
        assertThat(bag.count(player, 57)).isEqualTo(135661);
        verify(quests).rewardExperience(player, 698334, 76369);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"18864, 15493", "18865, 15494", "18868, 15495"})
    void monster_shouldGiveItsPlant(int monster, int plant) {
        play.startQuest(player, NAME, 1);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(plant, 1L));
    }

    @ParameterizedTest(name = "without the plant of {2}")
    @CsvSource({"18865, 18868, 18864", "18864, 18868, 18865", "18864, 18865, 18868"})
    void hunt_shouldGoOn_whileAPlantIsMissing(int first, int second, int missing) {
        play.startQuest(player, NAME, 1);

        play.kill(player, first);
        play.kill(player, second);

        assertThat(play.stepOf(player, NAME)).isOne();
    }

    @Test
    void end_shouldPayNothing_beforeThePlantsAreThere() {
        play.startQuest(player, NAME, 1);

        play.click(player, SALLY, "32743-end.htm");

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void sally_shouldTellMore_onlyToWhoHasCompleted() {
        play.firstTalk(player, play.npc(SALLY));
        play.click(player, SALLY, "32743-22.html");
        play.finishQuest(player, NAME);
        play.click(player, SALLY, "32743-22.html");
        play.click(player, SALLY, "32743-27.html");

        assertThat(play.pagesOf(player))
                .containsExactly("32743-20.html", "32743-22.html", "32743-23.html", "32743-27.html");
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
