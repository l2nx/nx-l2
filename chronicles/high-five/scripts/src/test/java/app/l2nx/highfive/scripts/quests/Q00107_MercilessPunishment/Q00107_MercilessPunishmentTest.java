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
package app.l2nx.highfive.scripts.quests.Q00107_MercilessPunishment;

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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00107_MercilessPunishmentTest {
    private static final String NAME = "Q00107_MercilessPunishment";
    private static final int HATOS = 30568;
    private static final int PARUGON = 30580;
    private static final int MESSENGER = 27041;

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
        play = new ScriptPlay(new Q00107_MercilessPunishment(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 10, 30568-01.htm", "ORC, 9, 30568-02.htm", "ORC, 10, 30568-03.htm"})
    void hatos_shouldAskOrcs_fromLevel10(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, HATOS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"24, 7000", "25, 0"})
    void letters_shouldBeCarriedThrough_andPaidOnce(int level, long beginnerShots) {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(level);
        play.click(player, HATOS, "30568-04.htm");
        play.talk(player, PARUGON);
        play.talk(player, PARUGON);
        assertThat(step()).isEqualTo(2);
        play.kill(player, MESSENGER);
        play.kill(player, MESSENGER);
        assertThat(bag.content()).isEqualTo(Map.of(1553, 1L, 1557, 1L));
        play.talk(player, HATOS);
        assertThat(lastPage()).isEqualTo("30568-06.html");
        play.click(player, HATOS, "30568-08.html");
        play.click(player, HATOS, "30568-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(1554, 1L, 1557, 1L));
        assertThat(step()).isEqualTo(4);
        play.kill(player, MESSENGER);
        play.talk(player, HATOS);
        assertThat(lastPage()).isEqualTo("30568-09.html");
        play.click(player, HATOS, "30568-10.html");
        play.click(player, HATOS, "30568-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(1555, 1L, 1556, 1L, 1557, 1L));
        assertThat(step()).isEqualTo(6);
        play.kill(player, MESSENGER);
        assertThat(step()).isEqualTo(7);

        play.talk(player, HATOS);
        play.talk(player, HATOS);

        assertThat(lastPage()).isEqualTo("alreadycompleted.htm");
        assertThat(bag.count(player, 1510)).isOne();
        assertThat(bag.count(player, 5789)).isEqualTo(beginnerShots);
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        for (int crystal = 4412; crystal <= 4416; crystal++) {
            assertThat(bag.count(player, crystal)).isEqualTo(10);
        }
        assertThat(bag.count(player, 57)).isEqualTo(14666);
        verify(quests).rewardExperience(player, 34565, 2962);
        verify(quests).celebrate(player);
        verify(player, beginnerShots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_026"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "at step {0} the letter {1}")
    @CsvSource({"2, 1557", "4, 1556", "6, 1558"})
    void messenger_shouldCarryTheLetter_ofTheStep(int atStep, int letter) {
        play.startQuest(player, NAME, atStep);
        if (atStep > 2) {
            bag.with(1557, 1);
        }
        if (atStep > 4) {
            bag.with(1556, 1);
        }

        play.kill(player, MESSENGER);

        assertThat(bag.count(player, letter)).isOne();
        assertThat(step()).isEqualTo(atStep + 1);
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {1557, 1556, 1558})
    void hatos_shouldNotPay_untilTheLostLetterIsFoundAgain(int lost) {
        play.startQuest(player, NAME, 7);
        bag.with(1557, 1).with(1556, 1).with(1558, 1);
        bag.take(player, lost, 1);
        play.talk(player, HATOS);
        assertThat(lastPage()).isEqualTo("30568-10.html");
        assertThat(bag.count(player, 1510)).isZero();

        play.kill(player, MESSENGER);
        play.talk(player, HATOS);

        assertThat(bag.count(player, 1510)).isOne();
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"3, 30568-05.html", "5, 30568-08.html"})
    void hatos_shouldSendOut_whoHasLostALetter(int atStep, String page) {
        play.startQuest(player, NAME, atStep);

        play.talk(player, HATOS);

        assertThat(lastPage()).isEqualTo(page);
    }

    @Test
    void lostFirstLetter_shouldBeFoundBeforeTheSecond() {
        play.startQuest(player, NAME, 4);

        play.kill(player, MESSENGER);
        assertThat(bag.content()).isEqualTo(Map.of(1557, 1L));
        assertThat(step()).isEqualTo(4);
        play.kill(player, MESSENGER);

        assertThat(bag.content()).isEqualTo(Map.of(1557, 1L, 1556, 1L));
        assertThat(step()).isEqualTo(5);
    }

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {3, 5})
    void givingUp_shouldPay200_andOpenTheOfferAgain(int atStep) {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(10);
        play.startQuest(player, NAME, atStep);

        play.click(player, HATOS, "30568-07.html");
        play.click(player, HATOS, "30568-07.html");
        play.talk(player, HATOS);

        assertThat(bag.count(player, 57)).isEqualTo(200);
        verify(player).tell(new SoundPlayed("ItemSound.quest_giveup"));
        assertThat(lastPage()).isEqualTo("30568-03.htm");
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
