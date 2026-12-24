/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00138_TempleChampionPart2;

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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00138_TempleChampionPart2Test {
    private static final String NAME = "Q00138_TempleChampionPart2";
    private static final int SYLVAIN = 30070;
    private static final int ANGUS = 30474;
    private static final int SLA = 30666;
    private static final int MANIFESTO = 10341;
    private static final int RELICS = 10342;
    private static final int ANGUS_RECOMMENDATION = 10343;
    private static final int PUPINAS_RECOMMENDATION = 10344;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00138_TempleChampionPart2(quests, bag));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void sla_shouldTakeEachThingOnce_andOnlyThenBeConvinced() {
        startedAt(6);
        bag.with(PUPINAS_RECOMMENDATION, 1).with(MANIFESTO, 1);

        play.click(player, SLA, "30666-08.html");
        play.click(player, SLA, "30666-03.html");
        final int skipped = step();
        play.click(player, SLA, "30666-02.html");
        play.click(player, SLA, "30666-02.html");
        play.click(player, SLA, "30666-03.html");
        play.click(player, SLA, "30666-03.html");
        play.click(player, SLA, "30666-08.html");

        assertThat(skipped).isEqualTo(6);
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(7);
    }

    @Test
    void angus_shouldTakeTheRelics_onlyWhenAllAreThere() {
        startedAt(4);
        bag.with(RELICS, 9);

        play.talk(player, ANGUS);
        final int withNine = step();
        bag.with(RELICS, 1);
        play.talk(player, ANGUS);
        play.talk(player, ANGUS);

        assertThat(withNine).isEqualTo(4);
        assertThat(step()).isEqualTo(5);
        assertThat(bag.content()).containsOnlyKeys(ANGUS_RECOMMENDATION).containsEntry(ANGUS_RECOMMENDATION, 1L);
    }

    @Test
    void reward_shouldPayOnce_withExperienceUpToLevel41() {
        startedAt(7);
        when(player.getLevel()).thenReturn(41);

        play.click(player, SYLVAIN, "30070-05.html");
        play.click(player, SYLVAIN, "30070-05.html");

        assertThat(bag.content()).containsEntry(Inventory.ADENA_ID, 84_593L);
        verify(quests).rewardExperience(player, 187_062, 11_307);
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
