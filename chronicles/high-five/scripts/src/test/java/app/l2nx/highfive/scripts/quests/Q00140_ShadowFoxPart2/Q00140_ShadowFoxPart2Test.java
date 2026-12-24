/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00140_ShadowFoxPart2;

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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00140_ShadowFoxPart2Test {
    private static final String NAME = "Q00140_ShadowFoxPart2";
    private static final int KLUCK = 30895;
    private static final int XENOVIA = 30912;
    private static final int CRYSTAL = 10347;
    private static final int OXYDE = 10348;
    private static final int CRYPTOGRAM = 10349;
    private final RandomGenerator random = mock(RandomGenerator.class);
    private MockedStatic<ClockBridge> clock;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00140_ShadowFoxPart2(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest
    @CsvSource({"20789, 0.45", "20790, 0.58", "20791, 1.0", "20792, 0.92"})
    void monster_shouldGiveCrystals_withItsChance_onlyForTheExperiment(int monster, double chance) {
        startedAt(2);
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();

        startedAt(3);
        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.chanceOf(CRYSTAL)).isEqualTo(chance);
        assertThat(bag.content()).containsOnlyKeys(CRYSTAL).containsEntry(CRYSTAL, 2L);
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void experiment_shouldGiveTheCryptogram_withTheThirdSuccess() {
        startedAt(3);
        bag.with(CRYSTAL, 22);
        when(random.nextInt(10)).thenReturn(8, 7, 0, 0);

        play.click(player, XENOVIA, "30912-14.html");
        final var afterTheFailure = bag.content();
        play.click(player, XENOVIA, "30912-14.html");
        play.click(player, XENOVIA, "30912-14.html");
        final var afterTwo = bag.content();
        play.click(player, XENOVIA, "30912-14.html");

        assertThat(afterTheFailure).containsOnlyKeys(CRYSTAL).containsEntry(CRYSTAL, 17L);
        assertThat(afterTwo).containsEntry(CRYSTAL, 7L).containsEntry(OXYDE, 2L);
        assertThat(bag.content()).containsOnlyKeys(CRYPTOGRAM);
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void experiment_shouldNeedFiveCrystals() {
        startedAt(3);
        bag.with(CRYSTAL, 4);

        play.click(player, XENOVIA, "30912-14.html");

        assertThat(bag.content()).containsEntry(CRYSTAL, 4L);
    }

    @Test
    void reward_shouldFollowTheCryptogram_andBePaidOnce() {
        startedAt(4);
        bag.with(CRYPTOGRAM, 1);
        when(player.getLevel()).thenReturn(42);

        play.click(player, KLUCK, "30895-11.html");
        final var early = bag.content();
        play.talk(player, KLUCK);
        play.click(player, KLUCK, "30895-11.html");
        play.click(player, KLUCK, "30895-11.html");

        assertThat(early).containsOnlyKeys(CRYPTOGRAM);
        assertThat(bag.content()).containsOnlyKeys(Inventory.ADENA_ID).containsEntry(Inventory.ADENA_ID, 18_775L);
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
