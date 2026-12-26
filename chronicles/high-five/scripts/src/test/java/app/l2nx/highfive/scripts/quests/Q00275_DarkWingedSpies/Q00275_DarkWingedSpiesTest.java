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
package app.l2nx.highfive.scripts.quests.Q00275_DarkWingedSpies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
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
class Q00275_DarkWingedSpiesTest {
    private static final String NAME = "Q00275_DarkWingedSpies";
    private static final int TANTUS = 30567;
    private static final int BAT = 20316;
    private static final int TRACKER = 27043;
    private static final int FANG = 1478;
    private static final int PARASITE = 1479;
    private static final Location PLACE = new Location(100, 200, 300);

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> called = new ArrayList<>();
    private final NpcAi ai = mock(NpcAi.class);
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        when(spawns.spawn(eq(TRACKER), any())).thenAnswer(call -> {
            final Attackable made = play.npc(TRACKER);
            WorldLoopExtension.runInPass(() -> Lives.begin(made));
            called.add(made);
            return made;
        });
        play = new ScriptPlay(new Q00275_DarkWingedSpies(quests, bag, spawns, ScriptPlay.timers(), ai));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        replication.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"ELF, 11, 30567-00.htm", "ORC, 10, 30567-01.htm", "ORC, 11, 30567-02.htm"})
    void tantus_shouldAskOrcs_fromLevel11(Race race, int level, String page) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, TANTUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0} fangs held, a roll of {1}")
    @CsvSource({"10, 0, 0", "11, 9, 1", "11, 10, 0", "65, 0, 1", "66, 0, 0"})
    void bat_shouldGiveAFang_andSometimesCallATracker(int held, int roll, int trackers) {
        started();
        bag.with(FANG, held);

        killWithARoll(100, roll, BAT);

        assertThat(bag.count(player, FANG)).isEqualTo(held + 1);
        assertThat(bag.chanceOf(FANG)).isEqualTo(1);
        assertThat(bag.count(player, PARASITE)).isEqualTo(trackers);
        verify(spawns, times(trackers)).spawn(TRACKER, PLACE);
    }

    @Test
    void tracker_shouldGiveFiveFangs_once() {
        callTheTracker();

        play.kill(player, called.getFirst());
        play.kill(player, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(FANG, 17L));
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void tracker_shouldGiveFiveFangs_eachOfTwo() {
        callTheTracker();
        killWithARoll(100, 0, BAT);

        play.kill(player, called.getFirst());
        play.kill(player, called.getLast());

        assertThat(called).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(FANG, 23L));
    }

    @Test
    void tracker_shouldGiveNothing_withoutTheParasite_orWith66Fangs() {
        callTheTracker();
        bag.takeAll(player, PARASITE);
        play.kill(player, called.getFirst());
        assertThat(bag.count(player, FANG)).isEqualTo(12);
        bag.with(PARASITE, 1).with(FANG, 54);

        play.kill(player, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(FANG, 66L, PARASITE, 1L));
    }

    @Test
    void tracker_shouldCompleteTheHunt_with65Fangs() {
        callTheTracker();
        bag.with(FANG, 53);

        play.kill(player, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(FANG, 70L));
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void tracker_shouldBelongToWhoCalledIt() {
        callTheTracker();
        final Player friend = friendInTheParty();
        play.startQuest(friend, NAME, 1);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(13);
        play.startQuest(stranger, NAME, 1);

        play.kill(stranger, called.getFirst());
        assertThat(bag.count(player, FANG)).isEqualTo(12);
        play.kill(friend, called.getFirst());

        assertThat(bag.count(player, FANG)).isEqualTo(17);
    }

    @Test
    void tracker_shouldLeave_afterTenMinutes() {
        callTheTracker();
        final Attackable tracker = called.getFirst();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(tracker);
    }

    @Test
    void deadTracker_shouldStay_andStillCount() {
        callTheTracker();
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        play.kill(player, called.getFirst());

        verify(spawns, never()).despawn(any());
        assertThat(bag.count(player, FANG)).isEqualTo(17);
    }

    @Test
    void tracker_shouldAttackThePlayersItSees_andNoOtherCreature() {
        final Attackable tracker = play.npc(TRACKER);
        final Creature other = mock(Creature.class);

        sees(tracker, other);
        sees(tracker, player);

        verify(ai).attack(tracker, player, 1);
        verify(ai, never()).attack(tracker, other, 1);
    }

    @Test
    void fangs_shouldBePaidOnce() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(11);
        play.startQuest(player, NAME, 2);
        bag.with(FANG, 70);

        play.talk(player, TANTUS);
        play.talk(player, TANTUS);

        assertThat(play.pagesOf(player)).containsExactly("30567-05.html", "30567-02.htm");
        assertThat(bag.count(player, 57)).isEqualTo(4200);
    }

    @Test
    void lostFang_shouldBeWonAgain_atTheStepBack() {
        play.startQuest(player, NAME, 2);
        bag.with(FANG, 69);
        play.talk(player, TANTUS);
        assertThat(play.pagesOf(player)).containsExactly("30567-04.html");
        assertThat(bag.count(player, FANG)).isEqualTo(69);

        play.kill(player, BAT);
        play.talk(player, TANTUS);

        assertThat(bag.count(player, 57)).isEqualTo(4200);
    }

    @Test
    void hunt_shouldShowWhatIsMissing_beforeAllFangsAreThere() {
        play.startQuest(player, NAME, 1);

        play.talk(player, TANTUS);

        assertThat(play.pagesOf(player)).containsExactly("30567-04.html");
    }

    @Test
    void monster_shouldGiveNothing_toWhoHasOnlyTalkedToTheNpc() {
        when(player.getRace()).thenReturn(Race.ORC);
        when(player.getLevel()).thenReturn(11);
        play.talk(player, TANTUS);

        play.kill(player, BAT);

        assertThat(bag.content()).isEmpty();
    }

    private void started() {
        when(player.getLocation()).thenReturn(PLACE);
        play.startQuest(player, NAME, 1);
    }

    private void callTheTracker() {
        started();
        bag.with(FANG, 11);
        killWithARoll(100, 0, BAT);
    }

    private void sees(Attackable tracker, Creature seen) {
        WorldLoopExtension.runInPass(() -> tracker.getTemplate()
                .getListeners(EventType.ON_CREATURE_SEE)
                .forEach(listener -> listener.executeEvent(new OnCreatureSee(tracker, seen), null)));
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
