/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00367_ElectrifyingRecharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00367_ElectrifyingRechargeTest {
    private static final String NAME = "Q00367_ElectrifyingRecharge";
    private static final int LORAIN = 30673;
    private static final int CATHEROK = 21035;
    private static final int LAMP_1 = 5875;
    private static final int LAMP_2 = 5876;
    private static final int LAMP_4 = 5878;
    private static final int LAMP_5 = 5879;
    private static final int BROKEN_LAMP = 5880;
    private static final int SHOCKS = 37;
    private static final int CHARGES = 0;
    private static final int BREAKS = 1;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Casting casting = mock(Casting.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00367_ElectrifyingRecharge(quests, bag, casting));
        player = play.player();
        when(player.getLevel()).thenReturn(37);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"36, 30673-03.html", "37, 30673-01.htm"})
    void lorain_shouldAskForHelp_fromLevel37(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, LORAIN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void lorain_shouldLendOneLamp_andTakeTheRefusal() {
        play.click(player, LORAIN, "30673-02.htm");
        play.click(player, LORAIN, "30673-02.htm");
        play.talk(player, LORAIN);
        play.click(player, LORAIN, "30673-05.html");
        play.click(player, LORAIN, "30673-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(LAMP_1, 1L));
        play.click(player, LORAIN, "30673-06.html");
        play.talk(player, LORAIN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30673-02.htm",
                        "30673-04.html",
                        "30673-05.html",
                        "30673-09.html",
                        "30673-06.html",
                        "30673-01.htm");
    }

    /** The step stays at 2 with the lamps after the first one. */
    @ParameterizedTest(name = "the lamp {1} at step {0}")
    @CsvSource({
        "1, 5875, 5876, 1",
        "1, 5876, 5877, 1",
        "1, 5877, 5878, 1",
        "1, 5878, 5879, 2",
        "2, 5875, 5876, 2",
        "2, 5878, 5879, 2"
    })
    void sting_shouldMakeTheLampBrighter(int step, int lamp, int brighter, int stepAfter) {
        play.startQuest(player, NAME, step);
        bag.with(lamp, 1);

        sting(player, CHARGES);

        assertThat(bag.content()).isEqualTo(Map.of(brighter, 1L));
        assertThat(step()).isEqualTo(stepAfter);
    }

    @ParameterizedTest(name = "the lamp {0}")
    @ValueSource(ints = {5875, 5876, 5877, 5878})
    void sting_shouldBreakTheLamp_andLorainGivesANewOne(int lamp) {
        play.startQuest(player, NAME, 1);
        bag.with(lamp, 1);

        sting(player, BREAKS);
        assertThat(bag.content()).isEqualTo(Map.of(BROKEN_LAMP, 1L));
        verify(quests).playFound(player);
        play.talk(player, LORAIN);
        play.talk(player, LORAIN);

        assertThat(bag.content()).isEqualTo(Map.of(LAMP_1, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30673-07.html", "30673-04.html");
    }

    @ParameterizedTest(name = "the roll {0}")
    @ValueSource(ints = {2, 36})
    void sting_shouldLeaveTheLampAsItIs_mostly(int roll) {
        play.startQuest(player, NAME, 1);
        bag.with(LAMP_1, 1);

        sting(player, roll);

        assertThat(bag.content()).isEqualTo(Map.of(LAMP_1, 1L));
    }

    @ParameterizedTest(name = "the roll {0}")
    @ValueSource(ints = {CHARGES, BREAKS})
    void sting_shouldNotTouchTheBrightestLamp(int roll) {
        play.startQuest(player, NAME, 2);
        bag.with(LAMP_5, 1);

        sting(player, roll);

        assertThat(bag.content()).isEqualTo(Map.of(LAMP_5, 1L));
    }

    @Test
    void catherok_shouldStingOnceInItsLife_andNotForAStranger() {
        final Player stranger = play.player();
        final Attackable catherok = play.npc(CATHEROK);
        play.startQuest(player, NAME, 1);
        bag.with(LAMP_1, 1);

        whenRolling(SHOCKS, CHARGES, () -> {
            play.attack(stranger, catherok, false);
            verifyNoInteractions(casting);
            assertThat(bag.content()).isEqualTo(Map.of(LAMP_1, 1L));
            play.attack(player, catherok, false);
            play.attack(player, catherok, true);
        });

        assertThat(bag.content()).isEqualTo(Map.of(LAMP_2, 1L));
        verify(casting)
                .cast(eq(catherok), argThat(skill -> (skill.getSkillId() == 4072) && (skill.getSkillLevel() == 4)));
    }

    @Test
    void sting_shouldReachThePartyMemberWhoseLampIsNotFull() {
        final Player attacker = play.player();
        final Player stranger = play.player();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(attacker, stranger, player)))
                .when(party)
                .collectMembers(any());
        when(attacker.getParty()).thenReturn(party);
        play.startQuest(attacker, NAME, 2);
        play.startQuest(player, NAME, 1);
        bag.with(LAMP_4, 1);
        doReturn(false).when(bag).has(attacker, LAMP_4);
        doReturn(true).when(bag).has(attacker, LAMP_5);

        sting(attacker, CHARGES);

        verify(bag).give(player, LAMP_5, 1);
        verify(bag, never()).give(eq(attacker), anyInt(), anyLong());
        verify(bag, never()).give(eq(stranger), anyInt(), anyLong());
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "the roll {0}")
    @CsvSource({
        "0, 4553",
        "1, 4554",
        "2, 4555",
        "3, 4556",
        "4, 4557",
        "5, 4558",
        "6, 4559",
        "7, 4560",
        "8, 4561",
        "9, 4562",
        "10, 4563",
        "11, 4564",
        "12, 4445",
        "13, 4445"
    })
    void lorain_shouldPayWithADye_andLendTheNextLamp(int roll, int dye) {
        play.startQuest(player, NAME, 2);
        bag.with(LAMP_5, 1);

        whenRolling(14, roll, () -> play.talk(player, LORAIN));
        play.talk(player, LORAIN);

        verify(bag).reward(any(), anyInt(), anyLong());
        verify(bag).reward(player, dye, 1);
        assertThat(bag.content()).isEqualTo(Map.of(LAMP_1, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30673-08.html", "30673-04.html");
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {1, 2})
    void lostLamp_shouldBeLentAgain_once(int step) {
        play.startQuest(player, NAME, step);

        play.talk(player, LORAIN);
        play.talk(player, LORAIN);

        assertThat(bag.content()).isEqualTo(Map.of(LAMP_1, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30673-04.html", "30673-04.html");
    }

    private void sting(Player attacker, int roll) {
        whenRolling(SHOCKS, roll, () -> play.attack(attacker, play.npc(CATHEROK), false));
    }

    /** The draw among so many answers with this number, any other draw with 0. */
    private static void whenRolling(int sides, int roll, Runnable action) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(sides)).thenReturn(roll);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            action.run();
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
