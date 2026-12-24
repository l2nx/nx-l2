/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00141_ShadowFoxPart3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00141_ShadowFoxPart3Test {
    private static final String NAME = "Q00141_ShadowFoxPart3";
    private static final int NATOOLS = 30894;
    private static final int CROKIAN_WARRIOR = 20791;
    private static final int REPORT = 10350;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00141_ShadowFoxPart3(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"20135, 0.53", "20791, 1.0", "20792, 0.92"})
    void monster_shouldGiveAReport_withItsChance(int monster, double chance) {
        startedAt(2);

        play.kill(player, monster);

        assertThat(bag.chanceOf(REPORT)).isEqualTo(chance);
        assertThat(bag.content()).containsOnlyKeys(REPORT).containsEntry(REPORT, 1L);
    }

    @Test
    void thirtiethReport_shouldEndTheHunt() {
        startedAt(2);
        bag.with(REPORT, 28);

        play.kill(player, CROKIAN_WARRIOR);
        final int before = step();
        play.kill(player, CROKIAN_WARRIOR);

        assertThat(before).isEqualTo(2);
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void choice_shouldNotBeReached_beforeTheReportsAndTheRequests() {
        startedAt(3);
        bag.with(REPORT, 30);

        play.click(player, NATOOLS, "30894-15.html");
        play.click(player, NATOOLS, "30894-18.html");
        play.talk(player, NATOOLS);
        play.click(player, NATOOLS, "30894-18.html");
        final int beforeTheRequests = step();
        play.click(player, NATOOLS, "30894-15.html");
        play.click(player, NATOOLS, "30894-18.html");

        assertThat(beforeTheRequests).isEqualTo(3);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void reward_shouldBePaidOnce_withExperienceUpToLevel42() {
        startedAt(4);
        when(player.getLevel()).thenReturn(42);

        play.click(player, NATOOLS, "30894-21.html");
        play.click(player, NATOOLS, "30894-21.html");

        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 88_888L);
        verify(quests).rewardExperience(player, 278_005, 17_058);
        assertThat(isCompleted()).isTrue();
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
