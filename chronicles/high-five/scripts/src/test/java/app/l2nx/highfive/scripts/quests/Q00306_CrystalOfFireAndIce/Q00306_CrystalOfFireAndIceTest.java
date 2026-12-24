/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00306_CrystalOfFireAndIce;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00306_CrystalOfFireAndIceTest {
    private static final int FLAME_SHARD = 1020;
    private static final int ICE_SHARD = 1021;

    @ParameterizedTest(name = "{0} drops {1} with the chance {2}")
    @CsvSource({
        "20109, " + FLAME_SHARD + ", 0.925",
        "20110, " + ICE_SHARD + ", 0.9",
        "20112, " + FLAME_SHARD + ", 0.9",
        "20113, " + ICE_SHARD + ", 0.925",
        "20114, " + FLAME_SHARD + ", 0.925",
        "20115, " + ICE_SHARD + ", 0.95"
    })
    void kill_shouldBringTheShard_withTheChanceOfTheTable(int monster, int shard, double chance) {
        final Items items = mock(Items.class);
        try (ScriptPlay play = new ScriptPlay(new Q00306_CrystalOfFireAndIce(new Quests(), items))) {
            final Player player = play.player();
            play.startQuest(player, "Q00306_CrystalOfFireAndIce", 1);

            play.kill(player, monster);

            verify(items).collect(eq(player), any(), eq(shard), eq(1), eq(0), eq(chance));
        }
    }
}
