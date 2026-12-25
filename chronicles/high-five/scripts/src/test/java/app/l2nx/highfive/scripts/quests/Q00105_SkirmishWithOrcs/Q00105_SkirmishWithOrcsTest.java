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
package app.l2nx.highfive.scripts.quests.Q00105_SkirmishWithOrcs;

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
import java.util.stream.IntStream;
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
class Q00105_SkirmishWithOrcsTest {
    private static final String NAME = "Q00105_SkirmishWithOrcs";
    private static final int KENDNELL = 30218;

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
        play = new ScriptPlay(new Q00105_SkirmishWithOrcs(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"HUMAN, 10, 30218-01.htm", "ELF, 9, 30218-02.htm", "ELF, 10, 30218-03.htm"})
    void kendell_shouldAskElves_fromLevel10(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, KENDNELL);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the chief {0}")
    @CsvSource({
        "27059, 1836, 1, 1844",
        "27060, 1837, 1, 1844",
        "27061, 1838, 1, 1844",
        "27062, 1839, 1, 1844",
        "27064, 1840, 3, 1845",
        "27065, 1841, 3, 1845",
        "27067, 1842, 3, 1845",
        "27068, 1843, 3, 1845"
    })
    void chief_shouldGiveTheTorque_onlyToWhoHoldsItsOrder(int chief, int order, int atStep, int torque) {
        play.startQuest(player, NAME, atStep);
        play.kill(player, chief);
        assertThat(bag.content()).isEmpty();
        bag.with(order, 1);

        play.kill(player, chief);
        play.kill(player, chief);

        assertThat(bag.count(player, torque)).isOne();
        assertThat(step()).isEqualTo(atStep + 1);
    }

    @ParameterizedTest(name = "mage {0}, level {1}")
    @CsvSource({
        "false, 24, 981, 1835, 1000, 5789, 7000",
        "true, 24, 754, 2509, 500, 5790, 3000",
        "false, 25, 981, 1835, 1000, 5789, 0"
    })
    void kendell_shouldGiveTheSecondOrder_andPayOnce(
            boolean mage, int level, int weapon, int shot, long shots, int beginnerShot, long beginnerShots) {
        when(player.getRace()).thenReturn(Race.ELF);
        when(player.getLevel()).thenReturn(level);
        when(player.isMageClass()).thenReturn(mage);
        play.click(player, KENDNELL, "30218-04.html");
        final int first = heldOrder();
        assertThat(first).isBetween(1836, 1839);
        play.kill(player, 27059 + (first - 1836));

        play.talk(player, KENDNELL);
        assertThat(lastPage()).isEqualTo("30218-07.html");
        final int second = heldOrder();
        assertThat(second).isBetween(1840, 1843);
        play.talk(player, KENDNELL);
        assertThat(lastPage()).isEqualTo("30218-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(second, 1L));
        play.kill(player, 27064 + (second - 1840) + (second >= 1842 ? 1 : 0));
        play.talk(player, KENDNELL);
        play.talk(player, KENDNELL);

        assertThat(bag.count(player, weapon)).isOne();
        assertThat(bag.count(player, shot)).isEqualTo(shots);
        assertThat(bag.count(player, beginnerShot)).isEqualTo(beginnerShots);
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        assertThat(bag.count(player, 57)).isEqualTo(17599);
        verify(quests).rewardExperience(player, 41478, 3555);
        verify(quests).celebrate(player);
        verify(player, beginnerShots > 0 ? times(1) : never())
                .tell(new SoundPlayed(mage ? "tutorial_voice_027" : "tutorial_voice_026"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({
        "2, 27059, 1836, 1844, 30218-06.html, 30218-07.html",
        "4, 27064, 1840, 1845, 30218-08.html, 30218-09.html"
    })
    void lostTorque_shouldBeTakenAgain(int step, int chief, int order, int torque, String waiting, String thanks) {
        play.startQuest(player, NAME, step);
        bag.with(order, 1);
        play.talk(player, KENDNELL);
        assertThat(step()).isEqualTo(step);

        play.kill(player, chief);
        assertThat(bag.count(player, torque)).isOne();
        play.talk(player, KENDNELL);

        assertThat(play.pagesOf(player)).containsExactly(waiting, thanks);
    }

    /** The old quest did not take it from who gave it up. */
    @Test
    void torqueOfAnEarlierTry_shouldNotStopTheQuest() {
        when(player.getRace()).thenReturn(Race.ELF);
        when(player.getLevel()).thenReturn(10);
        bag.with(1844, 1).with(1845, 1);
        play.click(player, KENDNELL, "30218-04.html");
        final int order = heldOrder();
        assertThat(bag.content()).isEqualTo(Map.of(order, 1L));

        play.kill(player, 27059 + (order - 1836));

        assertThat(step()).isEqualTo(2);
    }

    @Test
    void chief_shouldKeepTheTorque_fromWhoHoldsTheOrderOfAnother() {
        play.startQuest(player, NAME, 1);
        bag.with(1837, 1);

        play.kill(player, 27059);

        assertThat(bag.content()).isEqualTo(Map.of(1837, 1L));
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void lostOrder_shouldBeTheSameOne_whenGivenAgain() {
        when(player.getRace()).thenReturn(Race.ELF);
        when(player.getLevel()).thenReturn(10);
        play.click(player, KENDNELL, "30218-04.html");
        final int order = heldOrder();
        bag.take(player, order, 1);

        play.talk(player, KENDNELL);

        assertThat(bag.content()).isEqualTo(Map.of(order, 1L));
    }

    private int heldOrder() {
        return IntStream.rangeClosed(1836, 1843)
                .filter(order -> bag.has(player, order))
                .findFirst()
                .orElseThrow();
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
