/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00623_TheFinestFood;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00623_TheFinestFoodTest {
    private static final String QUEST = "Q00623_TheFinestFood";
    private static final int JEREMY = 31521;
    private static final int HAND_INS = 500;

    @Test
    void trophies_shouldBringARewardEveryTime() {
        final Items items = mock(Items.class);
        when(items.count(any(), anyInt())).thenReturn(100L);
        final Quests quests = spy(new Quests());
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        try (ScriptPlay play = new ScriptPlay(new Q00623_TheFinestFood(quests, items))) {
            final Player player = play.player();
            for (int handIn = 0; handIn < HAND_INS; handIn++) {
                play.startQuest(player, QUEST, 2);
                play.click(player, JEREMY, "31521-06.html");
            }
        }

        verify(items, times(HAND_INS)).rewardAdena(any(), anyLong());
    }
}
