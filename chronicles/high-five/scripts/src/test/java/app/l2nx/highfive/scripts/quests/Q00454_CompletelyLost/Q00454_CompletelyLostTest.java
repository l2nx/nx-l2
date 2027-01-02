/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00454_CompletelyLost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveFinished;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00454_CompletelyLostTest {
    // Of its own for each test: an escort leaves its timers behind.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final String NAME = "Q00454_CompletelyLost";
    private static final int SOLDIER = 32738;
    private static final int ERMIAN = 32736;
    private static final int THIS_SOLDIER = 101;
    private static final int ANOTHER_SOLDIER = 102;
    private static final String YES = "32738-04.htm";

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final Party party = mock(Party.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Attackable soldier;
    private Attackable another;
    private Player leader;
    private Player second;
    private Player third;

    @BeforeEach
    void begin() {
        world = mockStatic(World.class);
        play = new ScriptPlay(new Q00454_CompletelyLost(
                quests,
                bag,
                new SoldierEscort(quests, spawns, movements, speech, mock(NpcAi.class), ScriptPlay.timers())));
        soldier = soldier(THIS_SOLDIER);
        another = soldier(ANOTHER_SOLDIER);
        leader = member(11);
        second = member(12);
        third = member(13);
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void departure_shouldTakeEveryCompanion_andNobodyElse() {
        play.talk(leader, soldier);
        play.click(leader, soldier, YES);
        play.talk(second, soldier);
        play.click(second, soldier, YES);
        play.talk(third, soldier);
        play.click(second, soldier, "agree1");
        play.talk(leader, soldier);
        play.talk(third, soldier);
        play.click(third, soldier, YES);

        assertThat(play.pagesOf(leader)).containsExactly("32738-01.htm", YES, "32738-08.html");
        assertThat(play.pagesOf(second)).containsExactly("32738-01a.htm", "32738-04a.htm", "32738-06.html");
        assertThat(play.pagesOf(third)).containsExactly("32738-01a.htm", "32738-01c.htm", "32738-01c.htm");
        verify(movements).follow(soldier, leader);
        assertThat(isStarted(third)).isFalse();
    }

    @Test
    void stranger_shouldNotJoin() {
        final Player stranger = player(20);
        play.click(leader, soldier, YES);

        play.talk(stranger, soldier);
        play.click(stranger, soldier, YES);

        assertThat(play.pagesOf(stranger)).containsExactly("32738-01b.htm", "32738-01c.htm");
        assertThat(isStarted(stranger)).isFalse();
    }

    @Test
    void agree1_shouldAskForAParty_andAgree2_shouldGoAlone() {
        when(leader.isInParty()).thenReturn(false);
        play.click(leader, soldier, YES);

        play.click(leader, soldier, "agree1");
        verify(movements, never()).follow(soldier, leader);
        play.click(leader, soldier, "32738-07.html");
        play.click(leader, soldier, "agree2");

        assertThat(play.pagesOf(leader)).containsExactly(YES, "32738-05a.html", "32738-07.html", "32738-06.html");
        verify(movements).follow(soldier, leader);
    }

    @Test
    void success_shouldPayEveryCompanionOnce_butNotWhoWentToAnotherSoldier() {
        final Player elsewhere = member(14);
        play.click(leader, soldier, YES);
        play.click(second, soldier, YES);
        play.startQuest(third, NAME, 1);
        play.click(elsewhere, soldier, YES);
        WorldLoopExtension.runInPass(() -> quests.byName(elsewhere, NAME).drop());
        play.click(elsewhere, another, YES);
        play.click(leader, soldier, "agree2");
        standBeforeErmian();

        arrive(soldier);
        arrive(soldier);
        play.pass(Duration.ofSeconds(2));
        verify(speech).say(soldier, NpcStringId.SOB_TO_SEE_ERMIAN_AGAIN_CAN_I_GO_TO_MY_FAMILY_NOW);
        verify(spawns, never()).despawn(soldier);
        play.pass(Duration.ofSeconds(2));
        verify(spawns).despawn(soldier);

        for (Player paid : new Player[] {leader, second}) {
            final long before = items();
            play.talk(paid, ERMIAN);
            play.talk(paid, ERMIAN);
            assertThat(items() - before).isIn(1L, 3L);
            assertThat(play.pagesOf(paid)).endsWith("32736-03.html", "noquest.htm");
        }
        final long before = items();
        play.talk(third, ERMIAN);
        play.talk(elsewhere, ERMIAN);
        assertThat(items()).isEqualTo(before);
        assertThat(play.pagesOf(third)).containsExactly("32736-01.html");
        assertThat(play.pagesOf(elsewhere)).endsWith("32736-01.html");
    }

    @Test
    void whispers_shouldComeInTheirOrder_andThenTheEscortFails() {
        play.click(leader, soldier, YES);
        play.click(second, soldier, YES);
        play.click(leader, soldier, "agree2");
        when(soldier.calculateDistance2D(leader)).thenReturn(1_500.0);

        pass(5);

        final InOrder order = inOrder(speech);
        order.verify(speech).whisper(soldier, leader, NpcStringId.WHERE_ARE_YOU_I_CAN_T_SEE_ANYTHING);
        order.verify(speech).whisper(soldier, leader, NpcStringId.WHERE_ARE_YOU_REALLY_I_CAN_T_FOLLOW_YOU_LIKE_THIS);
        order.verify(speech).whisper(soldier, leader, NpcStringId.I_M_SORRY_THIS_IS_IT_FOR_ME);
        verify(spawns).despawn(soldier);
        play.talk(second, ERMIAN);
        play.talk(second, ERMIAN);
        assertThat(play.pagesOf(second)).endsWith("32736-02.html", "noquest.htm");
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "at {0} he is brought to his leader: {1}")
    @CsvSource({"5000, false", "5001, true", "6899, true", "6900, false", "31001, true", "32000, false"})
    void soldier_shouldFollowThroughATeleport(double distance, boolean brought) {
        play.click(leader, soldier, YES);
        play.click(leader, soldier, "agree2");
        when(soldier.calculateDistance2D(leader)).thenReturn(distance);

        pass(1);

        verify(movements, times(brought ? 1 : 0)).teleport(eq(soldier), any());
    }

    @Test
    void escort_shouldFail_whenItsTimeIsUp() {
        play.click(leader, soldier, YES);
        play.click(leader, soldier, "agree2");

        pass(60);
        verify(speech).whisper(soldier, leader, NpcStringId.IS_IT_STILL_LONG_OFF);
        pass(599);
        verify(spawns, never()).despawn(soldier);
        pass(1);

        verify(spawns).despawn(soldier);
        play.talk(leader, ERMIAN);
        assertThat(play.pagesOf(leader)).endsWith("32736-02.html");
    }

    @Test
    void swing_shouldBeRefused_andStopHimOnTheWay() {
        play.click(leader, soldier, YES);
        play.click(leader, soldier, "agree2");
        standBeforeErmian();

        assertThat(play.swing(third, soldier)).isTrue();
        assertThat(play.swing(third, soldier)).isTrue();
        arrive(soldier);
        play.pass(Duration.ofSeconds(2));

        verify(movements, times(2)).stay(soldier);
        verify(speech, times(1)).say(soldier, NpcStringId.GASP);
        play.talk(leader, ERMIAN);
        assertThat(play.pagesOf(leader)).endsWith("32736-01.html");
    }

    @Test
    void soldier_shouldWaitForACompanion_whenTheLeaderIsGone() {
        play.click(leader, soldier, YES);
        play.click(second, soldier, YES);
        play.click(leader, soldier, "agree2");
        world.when(() -> World.getPlayer(11)).thenReturn(null);

        pass(1);
        verify(movements).stay(soldier);
        play.talk(second, soldier);
        standBeforeErmian();
        arrive(soldier);

        verify(movements).follow(soldier, second);
        play.talk(second, ERMIAN);
        assertThat(play.pagesOf(second)).endsWith("32736-03.html");
    }

    @Test
    void anotherSoldier_shouldHaveNothing_whileTheirsWaits_andTakeThemAfterIt() {
        play.click(leader, soldier, YES);

        play.talk(leader, another);
        assertThat(isStarted(leader)).isTrue();
        // As after a respawn of the soldier they agreed with.
        world.when(() -> World.findObject(THIS_SOLDIER)).thenReturn(null);
        play.talk(leader, another);
        play.click(leader, another, YES);

        assertThat(play.pagesOf(leader)).containsExactly(YES, "noquest.htm", "32738-01.htm", YES);
        assertThat(isStarted(leader)).isTrue();
    }

    /** As a player who has the step and nothing written down. */
    @Test
    void oldState_shouldBeLedOn() {
        play.startQuest(leader, NAME, 1);

        play.talk(leader, ERMIAN);
        play.talk(leader, soldier);
        play.click(leader, soldier, YES);
        play.talk(leader, soldier);

        assertThat(play.pagesOf(leader)).containsExactly("32736-01.html", "32738-01.htm", YES, "32738-05.html");
    }

    @Test
    void ermian_shouldHaveNothing_forWhoHasNotTheQuest_andTheSoldierNothingBelowTheLevel() {
        when(leader.getLevel()).thenReturn(83);

        play.talk(leader, ERMIAN);
        play.talk(leader, soldier);

        assertThat(play.pagesOf(leader)).containsExactly("noquest.htm", "32738-03.htm");
    }

    @ParameterizedTest(name = "group {0}, draw {1}, recipe {2}: {4} of {3}")
    @CsvSource({
        "0, 0, true, 15792, 1",
        "0, 10, true, 15792, 1",
        "0, 11, true, 15798, 1",
        "0, 87, true, 15810, 1",
        "0, 88, true, 15811, 1",
        "0, 99, true, 15811, 1",
        "0, 99, false, 15771, 3",
        "1, 11, true, 15805, 1",
        "1, 12, true, 15796, 1",
        "1, 83, false, 15770, 3",
        "1, 84, false, 15771, 3",
        "1, 99, true, 15811, 1",
        "2, 10, false, 15673, 3",
        "2, 11, false, 15674, 3",
        "2, 99, true, 15811, 1"
    })
    void ermian_shouldPayFromTheTable(int group, int draw, boolean recipe, int itemId, long count) {
        play.startQuest(leader, NAME, 1);
        WorldLoopExtension.runInPass(() -> quests.byName(leader, NAME).set(QuestCounter.named("outcome"), 2));
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(3)).thenReturn(group);
        when(random.nextInt(100)).thenReturn(draw);
        when(random.nextBoolean()).thenReturn(recipe);

        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            play.talk(leader, ERMIAN);
        }

        assertThat(bag.content()).containsOnlyKeys(itemId);
        assertThat(bag.count(leader, itemId)).isEqualTo(count);
    }

    private Attackable soldier(int handle) {
        final Attackable npc = play.npc(SOLDIER);
        when(npc.getObjectId()).thenReturn(handle);
        world.when(() -> World.findObject(handle)).thenReturn(npc);
        return npc;
    }

    private Player player(int handle) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(handle);
        when(player.getLevel()).thenReturn(84);
        world.when(() -> World.getPlayer(handle)).thenReturn(player);
        return player;
    }

    private Player member(int handle) {
        final Player player = player(handle);
        when(player.isInParty()).thenReturn(true);
        when(player.getParty()).thenReturn(party);
        return player;
    }

    private void standBeforeErmian() {
        world.when(() -> World.forFirstVisibleObjectInRange(any(), eq(Npc.class), anyInt(), any(), any()))
                .thenAnswer(call -> {
                    call.<Consumer<Npc>>getArgument(4).accept(call.getArgument(0));
                    return null;
                });
    }

    private void arrive(Npc npc) {
        final OnNpcMoveFinished end = new OnNpcMoveFinished(npc);
        WorldLoopExtension.runInPass(() -> npc.getTemplate()
                .getListeners(EventType.ON_NPC_MOVE_FINISHED)
                .forEach(listener -> listener.executeEvent(end, null)));
    }

    private long items() {
        return bag.content().values().stream().mapToLong(Long::longValue).sum();
    }

    private boolean isStarted(Player player) {
        return WorldLoopExtension.callInPass(
                () -> quests.of(player, Q00454_CompletelyLost.class).isStarted());
    }

    private void pass(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }
}
