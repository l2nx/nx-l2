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
package app.l2nx.highfive.scripts.quests.Q00103_SpiritOfCraftsman;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import java.util.List;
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
class Q00103_SpiritOfCraftsmanTest {
    private static final String NAME = "Q00103_SpiritOfCraftsman";
    private static final int KAROYD = 30307;
    private static final int CECON = 30132;
    private static final int HARNE = 30144;
    private static final int ZOMBIE = 20015;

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
        play = new ScriptPlay(new Q00103_SpiritOfCraftsman(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 10, 30307-01.htm", "DARK_ELF, 9, 30307-02.htm", "DARK_ELF, 10, 30307-03.htm"})
    void karoyd_shouldAskDarkElves_fromLevel10(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, KAROYD);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the skeleton {0}")
    @ValueSource(ints = {20455, 20517, 20518})
    void skeleton_shouldGiveABone_upToTen(int skeleton) {
        play.startQuest(player, NAME, 3);
        bag.with(1107, 8);

        play.kill(player, skeleton);
        assertThat(step()).isEqualTo(3);
        play.kill(player, skeleton);
        play.kill(player, skeleton);

        assertThat(bag.count(player, 1107)).isEqualTo(10);
        assertThat(bag.chanceOf(1107)).isEqualTo(1);
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "level {0}, mage {1}")
    @CsvSource({"24, false, 7000, 1000, 0", "25, false, 0, 1000, 0", "24, true, 0, 0, 500"})
    void spirit_shouldBeCarriedThrough_andPaidOnce(
            int level, boolean mage, long beginnerShots, long soulshots, long spiritshots) {
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        when(player.getRace()).thenReturn(Race.DARK_ELF);
        when(player.getLevel()).thenReturn(level);
        when(player.isMageClass()).thenReturn(mage);
        play.click(player, KAROYD, "30307-05.htm");
        play.talk(player, CECON);
        play.talk(player, CECON);
        assertThat(bag.content()).isEqualTo(Map.of(969, 1L));
        play.talk(player, HARNE);
        play.talk(player, HARNE);
        assertThat(bag.content()).isEqualTo(Map.of(970, 1L));
        bag.with(1107, 9);
        play.talk(player, HARNE);
        assertThat(lastPage()).isEqualTo("30144-02.html");
        bag.with(1107, 1);
        play.talk(player, HARNE);
        play.talk(player, HARNE);
        assertThat(bag.content()).isEqualTo(Map.of(971, 1L));
        play.talk(player, CECON);
        play.talk(player, CECON);
        assertThat(bag.content()).isEqualTo(Map.of(972, 1L));
        play.kill(player, ZOMBIE);
        assertThat(bag.content()).isEqualTo(Map.of(973, 1L));
        assertThat(bag.chanceOf(973)).isEqualTo(0.5);
        play.talk(player, CECON);
        play.talk(player, CECON);
        assertThat(bag.content()).isEqualTo(Map.of(974, 1L));

        play.talk(player, KAROYD);
        play.talk(player, KAROYD);

        assertThat(bag.count(player, 5789)).isEqualTo(beginnerShots);
        assertThat(bag.count(player, 1835)).isEqualTo(soulshots);
        assertThat(bag.count(player, 2509)).isEqualTo(spiritshots);
        assertThat(bag.count(player, 1060)).isEqualTo(100);
        assertThat(bag.count(player, 4412)).isEqualTo(10);
        assertThat(bag.count(player, 57)).isEqualTo(19799);
        verify(bag).reward(player, 975, 1);
        verify(quests).rewardExperience(player, 46663, 3999);
        verify(player, beginnerShots > 0 ? times(1) : never()).tell(new SoundPlayed("tutorial_voice_026"));
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 100000, NpcStringId.ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void zombie_shouldLeaveItsHead_toThePartyMemberWhoHuntsForIt() {
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        play.startQuest(killer, NAME, 5);
        play.startQuest(player, NAME, 6);
        bag.with(972, 1);

        play.kill(killer, ZOMBIE);

        assertThat(bag.content()).isEqualTo(Map.of(973, 1L));
        assertThat(step()).isEqualTo(7);
        assertThat(play.stepOf(killer, NAME)).isEqualTo(5);
    }

    @Test
    void lostBones_shouldBeHuntedAgain() {
        play.startQuest(player, NAME, 4);
        bag.with(970, 1).with(1107, 9);

        play.kill(player, 20455);
        play.talk(player, HARNE);

        assertThat(bag.content()).isEqualTo(Map.of(971, 1L));
    }

    @Test
    void zombie_shouldKeepItsHead_fromWhoHasNoOil() {
        play.startQuest(player, NAME, 6);

        play.kill(player, ZOMBIE);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void lostZombieHead_shouldBeHuntedAgain_withoutTheOil() {
        play.startQuest(player, NAME, 7);

        play.kill(player, ZOMBIE);

        assertThat(bag.content()).isEqualTo(Map.of(973, 1L));
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
