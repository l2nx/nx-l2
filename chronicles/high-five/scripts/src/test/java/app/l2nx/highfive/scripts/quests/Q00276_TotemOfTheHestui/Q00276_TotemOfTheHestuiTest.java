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
package app.l2nx.highfive.scripts.quests.Q00276_TotemOfTheHestui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.NewbieGuide.NewbieGuide;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
class Q00276_TotemOfTheHestuiTest {
    private static final String NAME = "Q00276_TotemOfTheHestui";
    private static final int TANAPI = 30571;
    private static final int BEAR = 20479;
    private static final int TOTEM = 27044;
    private static final int PARASITE = 1480;
    private static final int CRYSTAL = 1481;
    private static final Location PLACE = new Location(100, 200, 300);

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> called = new ArrayList<>();
    private MockedStatic<Replication> replication;
    private MockedStatic<NewbieGuide> guide;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        guide = mockStatic(NewbieGuide.class);
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        when(spawns.spawn(eq(TOTEM), any())).thenAnswer(call -> {
            final Attackable made = play.npc(TOTEM);
            WorldLoopExtension.runInPass(() -> Lives.begin(made));
            called.add(made);
            return made;
        });
        play = new ScriptPlay(new Q00276_TotemOfTheHestui(quests, bag, spawns, ScriptPlay.timers()));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        guide.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 15, 30571-00.htm", "ORC, 14, 30571-01.htm", "ORC, 15, 30571-02.htm"})
    void tanapi_shouldAskOrcs_fromLevel15(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, TANAPI);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0} parasites, a roll of {1}: a totem {2}")
    @CsvSource({
        "38, 0, false",
        "39, 2, true",
        "39, 3, false",
        "49, 10, true",
        "49, 11, false",
        "59, 15, true",
        "59, 16, false",
        "69, 20, true",
        "69, 21, false",
        "78, 21, false",
        "79, 99, true"
    })
    void bear_shouldCallTheTotem_byTheParasitesHeld(int held, int roll, boolean totem) {
        started();
        bag.with(PARASITE, held);

        killWithARoll(100, roll, BEAR);

        assertThat(bag.count(player, PARASITE)).isEqualTo(totem ? 0 : held + 1);
        verify(spawns, times(totem ? 1 : 0)).spawn(TOTEM, PLACE);
    }

    @Test
    void totem_shouldGiveTheCrystal_toWhoCalledIt() {
        callTheTotem();
        final Player friend = friendInTheParty();
        play.startQuest(friend, NAME, 1);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(13);
        play.startQuest(stranger, NAME, 1);

        play.kill(stranger, called.getFirst());
        assertThat(bag.content()).isEmpty();
        play.kill(friend, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
        assertThat(bag.chanceOf(CRYSTAL)).isEqualTo(1);
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void totem_shouldLeave_afterTenMinutes() {
        callTheTotem();
        final Attackable totem = called.getFirst();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(totem);
    }

    @Test
    void deadTotem_shouldStay_andStillCount() {
        callTheTotem();
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        play.kill(player, called.getFirst());

        verify(spawns, never()).despawn(any());
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
    }

    @Test
    void crystal_shouldBeRewardedOnce() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(15);
        play.startQuest(player, NAME, 2);
        bag.with(CRYSTAL, 1);

        play.talk(player, TANAPI);
        play.talk(player, TANAPI);

        assertThat(play.pagesOf(player)).containsExactly("30571-05.html", "30571-02.htm");
        verify(bag).reward(player, 29, 1);
        verify(bag).reward(player, 1500, 1);
        guide.verify(() -> NewbieGuide.finishErrand(
                player, 10_000_000, NpcStringId.LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE));
    }

    @Test
    void lostCrystal_shouldBeWonAgain_atTheStepBack() {
        when(player.getLocation()).thenReturn(PLACE);
        play.startQuest(player, NAME, 2);
        play.talk(player, TANAPI);
        assertThat(play.pagesOf(player)).containsExactly("30571-04.html");
        bag.with(PARASITE, 79);

        killWithARoll(100, 99, BEAR);
        play.kill(player, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void bear_shouldGiveNothing_whileTheCrystalIsThere() {
        play.startQuest(player, NAME, 2);
        bag.with(CRYSTAL, 1);

        play.kill(player, BEAR);

        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(15);
        play.talk(player, TANAPI);

        play.kill(player, BEAR);

        assertThat(bag.content()).isEmpty();
    }

    private void started() {
        when(player.getLocation()).thenReturn(PLACE);
        play.startQuest(player, NAME, 1);
    }

    private void callTheTotem() {
        started();
        bag.with(PARASITE, 79);
        killWithARoll(100, 99, BEAR);
    }

    private Player friendInTheParty() {
        final Player friend = play.player();
        when(friend.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(friend, player)))
                .when(party)
                .collectMembers(any());
        when(friend.getParty()).thenReturn(party);
        return friend;
    }

    private void killWithARoll(int bound, int roll, int monster) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(bound)).thenReturn(roll);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.kill(player, monster);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
