/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q10283_RequestOfIceMerchant.Q10283_RequestOfIceMerchant;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The quests in which one player at a time calls an NPC: whatever becomes of that player, the next one may call. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CallAnNpcTest {
    private static final int KIER = 32022;
    private static final int JINIA = 32760;
    private static final String LOOK_AROUND = "32022-02.html";

    @Test
    void jinia_shouldComeToTheNextPlayer_whenTheFirstLeftTheWorld() {
        final Spawns spawns = mock(Spawns.class);
        final List<Npc> spawned = new ArrayList<>();
        final Script quest = new Q10283_RequestOfIceMerchant(new Quests(), new Bag(), spawns, ScriptPlay.timers());
        try (ScriptPlay play = new ScriptPlay(quest)) {
            when(spawns.spawn(eq(JINIA), any())).thenAnswer(_ -> {
                final Npc jinia = play.npc(JINIA);
                spawned.add(jinia);
                return jinia;
            });
            doAnswer(gone -> {
                        when(gone.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                        return null;
                    })
                    .when(spawns)
                    .despawn(any());
            final Player first = player(play, quest, 1);
            final Player second = player(play, quest, 2);

            play.click(first, KIER, LOOK_AROUND);
            WorldLoopExtension.runInPass(() -> Lives.end(first));
            play.click(second, KIER, LOOK_AROUND);
            final int whileSheIsThere = spawned.size();
            play.pass(Duration.ofMinutes(3));
            play.click(second, KIER, LOOK_AROUND);

            assertThat(whileSheIsThere).isEqualTo(1);
            assertThat(spawned).hasSize(2);
        }
    }

    private static Player player(ScriptPlay play, Script quest, int objectId) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(objectId);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        play.startQuest(player, quest.name(), 2);
        return player;
    }
}
