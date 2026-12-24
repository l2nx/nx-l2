/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00137_TempleChampionPart1;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00137_TempleChampionPart1Test {
    private static final String NAME = "Q00137_TempleChampionPart1";
    private static final int SYLVAIN = 30070;
    private static final int GRANITE_GOLEM = 20083;
    private static final int FRAGMENT = 10340;
    private static final int EXECUTOR = 10334;
    private static final int MISSIONARY = 10339;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00137_TempleChampionPart1(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void test_shouldNotBePassed_withoutTheAnswers() {
        startedAt(1);

        play.click(player, SYLVAIN, "30070-08.html");
        final int skipped = step();
        play.click(player, SYLVAIN, "30070-05.html");
        play.click(player, SYLVAIN, "30070-06.html");
        play.click(player, SYLVAIN, "30070-08.html");

        assertThat(skipped).isEqualTo(1);
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void thirtiethFragment_shouldEndTheHunt() {
        startedAt(2);
        bag.with(FRAGMENT, 28);

        play.kill(player, GRANITE_GOLEM);
        final int before = step();
        play.kill(player, GRANITE_GOLEM);

        assertThat(before).isEqualTo(2);
        assertThat(step()).isEqualTo(3);
        assertThat(bag.content()).containsEntry(FRAGMENT, 30L);
    }

    @Test
    void hunt_shouldGoOn_forWhoHasLostAPiece_untilTheReportIsHandedIn() {
        startedAt(3);
        bag.with(FRAGMENT, 28);

        play.kill(player, GRANITE_GOLEM);
        play.talk(player, SYLVAIN);
        assertThat(bag.content()).containsOnlyKeys(FRAGMENT).containsEntry(FRAGMENT, 29L);
        play.kill(player, GRANITE_GOLEM);
        play.talk(player, SYLVAIN);
        play.kill(player, GRANITE_GOLEM);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30070-09.html");
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void report_shouldBeHandedInOnce_andNoFragmentBeGivenAfter() {
        startedAt(3);
        bag.with(FRAGMENT, 30);

        play.talk(player, SYLVAIN);
        play.talk(player, SYLVAIN);
        play.kill(player, GRANITE_GOLEM);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("30070-09.html", "30070-10.html");
    }

    @Test
    void reward_shouldNeedBothTokens() {
        reportHandedIn();
        bag.with(EXECUTOR, 1);
        play.click(player, SYLVAIN, "30070-16.html");
        bag.takeAll(player, EXECUTOR);
        bag.with(MISSIONARY, 1);
        play.click(player, SYLVAIN, "30070-16.html");

        assertThat(bag.content()).containsOnlyKeys(MISSIONARY);
        assertThat(isCompleted()).isFalse();
    }

    @Test
    void reward_shouldPayWithExperience_upToLevel40() {
        reportHandedIn();
        bag.with(EXECUTOR, 1).with(MISSIONARY, 1);
        when(player.getLevel()).thenReturn(40);

        play.click(player, SYLVAIN, "30070-16.html");

        assertThat(bag.content()).containsOnlyKeys(Inventory.ADENA_ID).containsEntry(Inventory.ADENA_ID, 69_146L);
        verify(quests).rewardExperience(player, 219_975, 13_047);
        assertThat(isCompleted()).isTrue();
    }

    @Test
    void reward_shouldPayNoExperience_atLevel41() {
        reportHandedIn();
        bag.with(EXECUTOR, 1).with(MISSIONARY, 1);
        when(player.getLevel()).thenReturn(41);

        play.click(player, SYLVAIN, "30070-16.html");

        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 69_146L);
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
    }

    private void reportHandedIn() {
        startedAt(3);
        bag.with(FRAGMENT, 30);
        play.talk(player, SYLVAIN);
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
