/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.SilentValley;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptEvents;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SilentValleyTest {
    private static final int CHEST = 18_693;

    private final Death death = mock(Death.class);
    private final Drops drops = mock(Drops.class);

    @Test
    void chest_shouldBreakOnce_whenTwoBlowsReachItTogether() {
        try (ScriptPlay play = new ScriptPlay(new SilentValley(
                mock(Casting.class),
                death,
                drops,
                mock(NpcAi.class),
                mock(ScriptEvents.class),
                mock(Spawns.class),
                mock(Speech.class),
                ScriptPlay.timers()))) {
            final Attackable chest = play.npc(CHEST);
            doAnswer(_ -> when(chest.isDead()).thenReturn(true)).when(death).kill(eq(chest), any());

            play.attack(play.player(), chest, true);
            play.attack(play.player(), chest, true);

            verify(drops).drop(eq(chest), any(), anyInt(), anyLong());
        }
    }
}
