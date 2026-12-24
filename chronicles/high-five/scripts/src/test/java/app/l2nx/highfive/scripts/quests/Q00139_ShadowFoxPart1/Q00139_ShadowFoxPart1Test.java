/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00139_ShadowFoxPart1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00139_ShadowFoxPart1Test {
    private static final String NAME = "Q00139_ShadowFoxPart1";
    private static final int MIA = 30896;
    private static final int LIZARDMAN = 20784;
    private static final int FRAGMENT = 10345;
    private static final int CHEST = 10346;
    private final RandomGenerator random = mock(RandomGenerator.class);
    private MockedStatic<ClockBridge> clock;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00139_ShadowFoxPart1(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @Test
    void kill_shouldFindAChestOrAPieceOfTheKey_untilTheEvidenceIsHandedIn() {
        startedAt(2);
        when(random.nextInt(100)).thenReturn(67);
        when(random.nextInt(11)).thenReturn(0, 1);

        play.kill(player, LIZARDMAN);
        play.kill(player, LIZARDMAN);

        assertThat(bag.content()).containsOnlyKeys(FRAGMENT, CHEST);
    }

    @Test
    void key_shouldNotBeTried_withoutAllPieces() {
        startedAt(2);
        bag.with(FRAGMENT, 9).with(CHEST, 1);

        play.click(player, MIA, "30896-17.html");
        bag.with(FRAGMENT, 1);
        bag.takeAll(player, CHEST);
        play.click(player, MIA, "30896-17.html");

        assertThat(bag.content()).containsEntry(FRAGMENT, 10L);
        assertThat(play.pagesOf(player)).containsExactly("30896-14.html", "30896-14.html");
    }

    @Test
    void key_shouldCostTenPiecesAndAChest_whenItFails_andAll_whenItFits() {
        startedAt(2);
        bag.with(FRAGMENT, 25).with(CHEST, 2);
        when(random.nextInt(20)).thenReturn(2, 3);

        play.click(player, MIA, "30896-19.html");
        play.click(player, MIA, "30896-17.html");
        final var afterTheFailure = bag.content();
        play.click(player, MIA, "30896-17.html");

        assertThat(afterTheFailure).containsEntry(FRAGMENT, 15L).containsEntry(CHEST, 1L);
        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("30896-16.html", "30896-17.html");
    }

    @Test
    void whoHasHandedInTheEvidence_shouldGetNoMore_andLeaveTheDrawToTheOthers() {
        startedAt(2);
        bag.with(FRAGMENT, 10).with(CHEST, 1);
        when(random.nextInt(20)).thenReturn(3);
        when(random.nextInt(11)).thenReturn(1);
        final Attackable lizardman = play.npc(LIZARDMAN);
        play.click(player, MIA, "30896-17.html");

        play.kill(player, lizardman);
        assertThat(bag.content()).isEmpty();
        final Player member = play.player();
        play.startQuest(member, NAME, 2);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(player, member)))
                .when(party)
                .collectMembers(any());
        when(player.getParty()).thenReturn(party);
        play.kill(player, lizardman);

        verify(bag).collect(member, lizardman, FRAGMENT, 1, 0);
        assertThat(bag.content()).containsOnlyKeys(FRAGMENT).containsEntry(FRAGMENT, 1L);
    }

    @Test
    void reward_shouldBePaidOnce() {
        startedAt(2);
        bag.with(FRAGMENT, 10).with(CHEST, 1);
        when(random.nextInt(20)).thenReturn(3);
        when(player.getLevel()).thenReturn(42);

        play.click(player, MIA, "30896-17.html");
        play.click(player, MIA, "30896-19.html");
        play.click(player, MIA, "30896-19.html");

        assertThat(bag.content()).containsOnlyKeys(Inventory.ADENA_ID).containsEntry(Inventory.ADENA_ID, 14_050L);
        verify(quests).rewardExperience(player, 30_000, 2_000);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private boolean isCompleted() {
        return WorldLoopExtension.callInPass(
                () -> QuestLog.stateOf(player, NAME).isCompleted());
    }
}
