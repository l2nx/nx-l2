/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TalksTest {
    private static final int HANDLE = 268_439_001;

    private final Player player = WorldTestObjects.player(268_439_000);

    @Test
    void npcOf_shouldForgetTheNpc_whenItLeftTheWorldAndAnotherHasItsHandle() {
        final Npc warehouse = npc(30_054);
        final Npc guard = npc(30_039);

        WorldLoopExtension.runInPass(() -> {
            assertThat(Talks.npcOf(player)).isNull();
            World.addObject(warehouse);
            Talks.turnTo(player, warehouse);
            assertThat(Talks.npcOf(player)).isSameAs(warehouse);

            World.removeObject(warehouse);
            assertThat(Talks.npcOf(player)).isNull();

            World.addObject(guard);
            assertThat(Talks.npcOf(player)).isNull();
            World.removeObject(guard);
        });
    }

    private static Npc npc(int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getObjectId()).thenReturn(HANDLE);
        when(npc.getId()).thenReturn(npcId);
        return npc;
    }
}
