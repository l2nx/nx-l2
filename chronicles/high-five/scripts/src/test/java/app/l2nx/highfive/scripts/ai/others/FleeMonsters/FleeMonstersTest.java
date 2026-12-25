/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.FleeMonsters;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FleeMonstersTest {
    private static final int ELPY = 20_432;

    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);

    @Test
    void elpy_shouldRunFromABlow_andLiveOnWhenItHasArrived() {
        try (ScriptPlay play = new ScriptPlay(new FleeMonsters(ai, movements))) {
            final Attackable elpy = play.npc(ELPY);
            doAnswer(_ -> when(elpy.isCoreAIDisabled()).thenReturn(true))
                    .when(ai)
                    .pause(elpy);
            final Player hunter = play.player();

            play.finishMove(elpy);
            verifyNoInteractions(ai);

            play.attack(hunter, elpy, false);
            verify(ai).pause(elpy);
            verify(movements).fleeFrom(eq(elpy), any(), eq(500));

            play.finishMove(elpy);
            final InOrder calm = inOrder(ai);
            calm.verify(ai).forgetHate(elpy);
            calm.verify(ai).resume(elpy);
        }
    }
}
