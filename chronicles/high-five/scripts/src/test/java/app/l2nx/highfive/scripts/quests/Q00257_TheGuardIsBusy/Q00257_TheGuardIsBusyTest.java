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
package app.l2nx.highfive.scripts.quests.Q00257_TheGuardIsBusy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00257_TheGuardIsBusyTest {
    private static final String NAME = "Q00257_TheGuardIsBusy";
    private static final int GILBERT = 30039;
    private static final int ORC_ARCHER = 20006;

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
        play = new ScriptPlay(new Q00257_TheGuardIsBusy(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"5, 30039-01.html", "6, 30039-02.htm"})
    void gilbert_shouldAsk_fromLevel6(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GILBERT);

        assertThat(lastPage()).isEqualTo(page);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20093, 1085, 0.85",
        "20096, 1085, 0.95",
        "20098, 1085, 1",
        "20130, 752, 0.7",
        "20131, 752, 0.9",
        "20132, 1086, 0.7",
        "20342, 1086, 1",
        "20343, 1086, 0.85"
    })
    void monster_shouldGiveItsProof_withItsChance(int monster, int proof, double chance) {
        play.startQuest(player, NAME, 1);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(proof, 1L));
        assertThat(bag.chanceOf(proof)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"0.19, 2", "0.2, 1"})
    void archer_shouldAlwaysGiveAnAmulet_andSometimesTwo(double draw, long amulets) {
        play.startQuest(player, NAME, 1);
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextDouble()).thenReturn(draw);

        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.kill(player, ORC_ARCHER);
        }

        assertThat(bag.content()).isEqualTo(Map.of(752, amulets));
        assertThat(bag.chanceOf(752)).isEqualTo(1);
    }

    @ParameterizedTest(name = "{0} amulets, {1} necklaces, {2} fangs")
    @CsvSource({"1, 0, 0, 10", "0, 1, 0, 20", "0, 0, 1, 20", "5, 2, 2, 130", "5, 3, 2, 1150"})
    void proofs_shouldBePaidOnce(int amulets, int necklaces, int fangs, long adena) {
        play.startQuest(player, NAME, 1);
        hold(752, amulets);
        hold(1085, necklaces);
        hold(1086, fangs);

        play.talk(player, GILBERT);
        play.talk(player, GILBERT);

        assertThat(play.pagesOf(player)).containsExactly("30039-07.html", "30039-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(57, adena));
        guide.verify(() -> NewbieGuide.finishErrand(
                player,
                NewbieGuide.ERRAND_FOR_SHOTS,
                NpcStringId.ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @ParameterizedTest(name = "mage {0}")
    @CsvSource({"false, 5789, 6000, tutorial_voice_026", "true, 5790, 3000, tutorial_voice_027"})
    void firstPay_shouldComeWithShots(boolean mage, int shots, long count, String voice) {
        when(player.isMageClass()).thenReturn(mage);
        guide.when(() -> NewbieGuide.takesTheFirstShots(player)).thenReturn(true);
        play.startQuest(player, NAME, 1);
        bag.with(752, 1);

        play.talk(player, GILBERT);

        assertThat(bag.content()).isEqualTo(Map.of(57, 10L, shots, count));
        verify(player).tell(new SoundPlayed(voice));
    }

    @Test
    void quitting_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(6);
        play.click(player, GILBERT, "30039-03.htm");
        assertThat(bag.content()).isEqualTo(Map.of(1084, 1L));
        play.click(player, GILBERT, "30039-06.html");
        play.click(player, GILBERT, "30039-05.html");

        play.talk(player, GILBERT);

        assertThat(play.pagesOf(player))
                .containsExactly("30039-03.htm", "30039-06.html", "30039-05.html", "30039-02.htm");
    }

    @Test
    void monster_shouldGiveNothing_toAStranger() {
        play.kill(player, 20130);

        assertThat(bag.content()).isEmpty();
    }

    private void hold(int item, int count) {
        if (count > 0) {
            bag.with(item, count);
        }
    }

    private String lastPage() {
        return play.pagesOf(player).getLast();
    }
}
