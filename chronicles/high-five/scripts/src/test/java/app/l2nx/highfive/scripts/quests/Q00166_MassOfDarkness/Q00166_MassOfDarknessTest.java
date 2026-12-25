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
package app.l2nx.highfive.scripts.quests.Q00166_MassOfDarkness;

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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00166_MassOfDarknessTest {
    private static final String NAME = "Q00166_MassOfDarkness";
    private static final int UNDRIAS = 30130;
    private static final int IRIA = 30135;
    private static final int DORANKUS = 30139;
    private static final int TRUDY = 30143;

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
        play = new ScriptPlay(new Q00166_MassOfDarkness(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 2, 30130-00.htm", "DARK_ELF, 1, 30130-01.htm", "DARK_ELF, 2, 30130-02.htm"})
    void undrias_shouldAskDarkElves_fromLevel2(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, UNDRIAS);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void items_shouldBeGatheredAndPaidOnce() {
        when(player.getRace()).thenReturn(Race.DARK_ELF);
        when(player.getLevel()).thenReturn(2);
        play.click(player, UNDRIAS, "30130-03.htm");
        for (int npc : new int[] {IRIA, DORANKUS, TRUDY}) {
            play.talk(player, npc);
            play.talk(player, npc);
        }
        assertThat(bag.content()).isEqualTo(Map.of(1088, 1L, 1089, 1L, 1090, 1L, 1091, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);

        play.talk(player, UNDRIAS);
        play.talk(player, UNDRIAS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30130-03.htm",
                        "30135-01.html",
                        "30135-02.html",
                        "30139-01.html",
                        "30139-02.html",
                        "30143-01.html",
                        "30143-02.html",
                        "30130-05.html",
                        "alreadycompleted.htm");
        assertThat(bag.count(player, 57)).isEqualTo(2966);
        verify(quests).rewardExperience(player, 5672, 466);
        guide.verify(() ->
                NewbieGuide.finishErrand(player, 1, NpcStringId.DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "without the item of {0}")
    @CsvSource({"30135, 1090, 1091", "30139, 1089, 1091", "30143, 1089, 1090"})
    void lostItem_shouldBeGivenAgain(int npc, int held, int alsoHeld) {
        play.startQuest(player, NAME, 2);
        bag.with(1088, 1).with(held, 1).with(alsoHeld, 1);
        play.talk(player, UNDRIAS);
        assertThat(lastPage()).isEqualTo("30130-04.html");

        play.talk(player, npc);
        play.talk(player, UNDRIAS);

        assertThat(lastPage()).isEqualTo("30130-05.html");
    }

    @Test
    void lostLetter_shouldBeGivenAgain_byUndrias() {
        play.startQuest(player, NAME, 1);

        play.talk(player, UNDRIAS);

        assertThat(bag.content()).isEqualTo(Map.of(1088, 1L));
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
