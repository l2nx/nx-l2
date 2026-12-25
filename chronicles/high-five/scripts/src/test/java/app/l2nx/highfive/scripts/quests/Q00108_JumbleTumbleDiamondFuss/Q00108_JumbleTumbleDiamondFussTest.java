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
package app.l2nx.highfive.scripts.quests.Q00108_JumbleTumbleDiamondFuss;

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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00108_JumbleTumbleDiamondFussTest {
    private static final String NAME = "Q00108_JumbleTumbleDiamondFuss";
    private static final int GOUPH = 30523;
    private static final int REEP = 30516;
    private static final int TOROCCO = 30555;
    private static final int MARON = 30529;
    private static final int BRUNON = 30526;
    private static final int MURDOC = 30521;
    private static final int AIRY = 30522;
    private static final int GOBLIN_LEADER = 20323;
    private static final int BLADE_BAT = 20480;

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
        play = new ScriptPlay(new Q00108_JumbleTumbleDiamondFuss(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ORC, 10, 30523-01.htm", "DWARF, 9, 30523-02.htm", "DWARF, 10, 30523-03.htm"})
    void gouph_shouldAskDwarves_fromLevel10(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GOUPH);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "mage {0}, level {1}")
    @CsvSource({"false, 24, 7000, 0", "true, 24, 0, 3000", "false, 25, 0, 0"})
    void diamond_shouldBeCarriedThrough_andPaidOnce(boolean mage, int level, long soulshots, long spiritshots) {
        when(player.getRace()).thenReturn(Race.DWARF);
        when(player.getLevel()).thenReturn(level);
        when(player.isMageClass()).thenReturn(mage);
        play.click(player, GOUPH, "30523-04.htm");
        talkTwice(REEP, 1560);
        play.click(player, TOROCCO, "30555-02.html");
        play.click(player, TOROCCO, "30555-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(1561, 1L));
        talkTwice(MARON, 1562);
        play.click(player, BRUNON, "30526-02.html");
        play.click(player, BRUNON, "30526-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(1563, 1L));
        bag.with(1564, 9).with(1565, 9);
        play.kill(player, GOBLIN_LEADER);
        assertThat(step()).isEqualTo(6);
        talkTwice(BRUNON, 1566);
        talkTwice(GOUPH, 1567);
        talkTwice(BRUNON, 1568);
        talkTwice(MURDOC, 1569);
        talkTwice(AIRY, 1570);
        play.kill(player, BLADE_BAT);
        play.kill(player, BLADE_BAT);
        assertThat(bag.content()).isEqualTo(Map.of(1571, 1L));
        assertThat(step()).isEqualTo(12);

        play.talk(player, GOUPH);
        play.talk(player, GOUPH);

        assertThat(lastPage()).isEqualTo("alreadycompleted.htm");
        assertThat(bag.count(player, 1511)).isOne();
        assertThat(bag.count(player, 5789)).isEqualTo(soulshots);
        assertThat(bag.count(player, 5790)).isEqualTo(spiritshots);
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        for (int crystal = 4412; crystal <= 4416; crystal++) {
            assertThat(bag.count(player, crystal)).isEqualTo(10);
        }
        assertThat(bag.count(player, 57)).isEqualTo(14666);
        verify(quests).rewardExperience(player, 34565, 2962);
        verify(quests).celebrate(player);
        verify(player, soulshots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_026"));
        verify(player, spiritshots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_027"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "the monster {0} at step {1}")
    @CsvSource({
        "20323, 5, 1564, 0.8",
        "20323, 5, 1565, 0.8",
        "20324, 5, 1564, 0.6",
        "20324, 5, 1565, 0.6",
        "20480, 11, 1571, 0.2"
    })
    void monster_shouldGiveItsTrophy_withItsChance(int monster, int atStep, int trophy, double chance) {
        play.startQuest(player, NAME, atStep);

        play.kill(player, monster);

        assertThat(bag.count(player, trophy)).isOne();
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
    }

    @Test
    void gems_shouldEndTheHunt_onlyWhenBothKindsAreTen() {
        play.startQuest(player, NAME, 5);
        bag.with(1564, 8).with(1565, 9);

        play.kill(player, GOBLIN_LEADER);
        assertThat(step()).isEqualTo(5);
        verify(quests).playFound(player);
        play.kill(player, GOBLIN_LEADER);
        play.kill(player, GOBLIN_LEADER);

        assertThat(step()).isEqualTo(6);
        assertThat(bag.count(player, 1564)).isEqualTo(10);
        assertThat(bag.count(player, 1565)).isEqualTo(10);
    }

    @ParameterizedTest(name = "{0} aquamarines, {1} chrysoberyls")
    @CsvSource({"9, 10", "10, 9"})
    void brunon_shouldWaitForTheLostGem_whichTheGoblinsGiveAgain(int aquamarines, int chrysoberyls) {
        play.startQuest(player, NAME, 6);
        bag.with(1564, aquamarines).with(1565, chrysoberyls);
        play.talk(player, BRUNON);
        assertThat(lastPage()).isEqualTo("30526-03.html");

        play.kill(player, GOBLIN_LEADER);
        play.talk(player, BRUNON);

        assertThat(bag.content()).isEqualTo(Map.of(1566, 1L));
    }

    @Test
    void lostDiamond_shouldBeFoundAgain_withoutTheDrawing() {
        play.startQuest(player, NAME, 12);
        play.talk(player, GOUPH);
        assertThat(lastPage()).isEqualTo("30523-08.html");

        play.kill(player, BLADE_BAT);

        assertThat(bag.content()).isEqualTo(Map.of(1571, 1L));
    }

    @ParameterizedTest(name = "{2} at step {1}")
    @CsvSource({"30555, 2, 30555-02.html", "30526, 4, 30526-02.html"})
    void link_shouldSayNothingIsHere_withoutItsItem(int npc, int atStep, String link) {
        play.startQuest(player, NAME, atStep);

        play.click(player, npc, link);

        assertThat(lastPage()).isEqualTo("noquest.htm");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(atStep);
    }

    /** The second talk gives nothing. */
    private void talkTwice(int npc, int held) {
        play.talk(player, npc);
        play.talk(player, npc);
        assertThat(bag.content()).isEqualTo(Map.of(held, 1L));
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
