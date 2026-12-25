/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00106_ForgottenTruth;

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
class Q00106_ForgottenTruthTest {
    private static final String NAME = "Q00106_ForgottenTruth";
    private static final int THIFIELL = 30358;
    private static final int KARTA = 30133;
    private static final int ORC = 27070;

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
        play = new ScriptPlay(new Q00106_ForgottenTruth(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"HUMAN, 10, 30358-01.htm", "DARK_ELF, 9, 30358-02.htm", "DARK_ELF, 10, 30358-03.htm"})
    void thifiell_shouldAskDarkElves_fromLevel10(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, THIFIELL);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "mage {0}, level {1}")
    @CsvSource({"false, 24, 989, 1835, 1000, 0", "true, 24, 2373, 2509, 500, 3000", "true, 25, 2373, 2509, 500, 0"})
    void truth_shouldBeCarriedThrough_andPaidOnce(
            boolean mage, int level, int weapon, int shot, long shots, long beginnerShots) {
        when(player.getRace()).thenReturn(Race.DARK_ELF);
        when(player.getLevel()).thenReturn(level);
        when(player.isMageClass()).thenReturn(mage);
        play.click(player, THIFIELL, "30358-05.htm");
        play.talk(player, KARTA);
        play.talk(player, KARTA);
        assertThat(bag.content()).isEqualTo(Map.of(985, 1L));

        play.kill(player, ORC);
        assertThat(bag.content()).isEqualTo(Map.of(985, 1L, 986, 1L));
        assertThat(bag.chanceOf(986)).isEqualTo(0.2);
        assertThat(step()).isEqualTo(2);
        play.kill(player, ORC);
        play.kill(player, ORC);
        assertThat(bag.content()).isEqualTo(Map.of(985, 1L, 986, 1L, 987, 1L));
        assertThat(bag.chanceOf(987)).isEqualTo(0.2);
        assertThat(step()).isEqualTo(3);

        play.talk(player, KARTA);
        play.talk(player, KARTA);
        assertThat(bag.content()).isEqualTo(Map.of(988, 1L));

        play.talk(player, THIFIELL);
        play.talk(player, THIFIELL);

        assertThat(bag.count(player, weapon)).isOne();
        assertThat(bag.count(player, shot)).isEqualTo(shots);
        assertThat(bag.count(player, 5790)).isEqualTo(beginnerShots);
        assertThat(bag.count(player, 5789)).isZero();
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        for (int crystal = 4412; crystal <= 4416; crystal++) {
            assertThat(bag.count(player, crystal)).isEqualTo(10);
        }
        assertThat(bag.count(player, 57)).isEqualTo(10266);
        verify(quests).rewardExperience(player, 24195, 2074);
        verify(quests).celebrate(player);
        verify(player, beginnerShots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_027"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "with only {0}")
    @CsvSource({"986, 987", "987, 986"})
    void lostFind_shouldBeMadeAgain_atTheStepBack(int held, int lost) {
        play.startQuest(player, NAME, 3);
        bag.with(held, 1);
        play.talk(player, KARTA);
        assertThat(lastPage()).isEqualTo("30133-02.html");

        play.kill(player, ORC);
        play.talk(player, KARTA);

        assertThat(bag.chanceOf(lost)).isEqualTo(0.2);
        assertThat(bag.content()).isEqualTo(Map.of(988, 1L));
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
