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
package app.l2nx.highfive.scripts.quests.Q00158_SeedOfEvil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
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
class Q00158_SeedOfEvilTest {
    private static final String NAME = "Q00158_SeedOfEvil";
    private static final int BIOTIN = 30031;
    private static final int NERKAS = 27016;

    private final Speech speech = mock(Speech.class);

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00158_SeedOfEvil(quests, bag, speech));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"20, 30031-01.html", "21, 30031-02.htm"})
    void biotin_shouldAsk_fromLevel21(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, BIOTIN);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void tablet_shouldBeBroughtAndPaidOnce() {
        when(player.getLevel()).thenReturn(21);
        play.click(player, BIOTIN, "30031-03.htm");
        play.talk(player, BIOTIN);
        play.kill(player, NERKAS);
        play.kill(player, NERKAS);
        assertThat(bag.content()).isEqualTo(Map.of(1025, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.talk(player, BIOTIN);
        play.talk(player, BIOTIN);

        assertThat(play.pagesOf(player))
                .containsExactly("30031-03.htm", "30031-04.html", "30031-05.html", "alreadycompleted.htm");
        assertThat(bag.count(player, 956)).isOne();
        assertThat(bag.count(player, 57)).isEqualTo(1495);
        verify(quests).rewardExperience(player, 17818, 927);
    }

    @Test
    void lostTablet_shouldBeWonAgain() {
        play.startQuest(player, NAME, 2);
        play.talk(player, BIOTIN);
        assertThat(lastPage()).isEqualTo("30031-04.html");

        play.kill(player, NERKAS);

        assertThat(bag.content()).isEqualTo(Map.of(1025, 1L));
    }

    @Test
    void nerkas_shouldChallengeOnce_andBoastAlsoToAStranger() {
        final Attackable nerkas = play.npc(NERKAS);
        WorldLoopExtension.runInPass(() -> Lives.begin(nerkas));

        play.attack(player, nerkas, false);
        play.attack(player, nerkas, false);
        play.kill(player, nerkas);

        verify(speech).say(nerkas, NpcStringId.HOW_DARE_YOU_CHALLENGE_ME);
        verify(speech).say(nerkas, NpcStringId.THE_POWER_OF_LORD_BELETH_RULES_THE_WHOLE_WORLD);
        assertThat(bag.content()).isEmpty();
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
