/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00025_HidingBehindTheTruth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

// The constructor registers the quest with the script engine; the mock runs the real handler without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00025_HidingBehindTheTruthTest {
    private static final int TRIOL_PAWN = 27218;

    private final Q00025_HidingBehindTheTruth quest = mock(Q00025_HidingBehindTheTruth.class, CALLS_REAL_METHODS);

    @Test
    void onAttack_shouldDoNothing_whenAPlayerWithoutTheQuestHitsThePawn() {
        final Npc pawn = mock(Npc.class);
        when(pawn.getId()).thenReturn(TRIOL_PAWN);
        when(pawn.getCurrentHp()).thenReturn(1.0);
        when(pawn.getMaxHp()).thenReturn(100);

        WorldLoopExtension.runInPass(() -> quest.onAttack(pawn, mock(Player.class), 1, false));

        verify(pawn, never()).say(any(), any(NpcStringId.class));
        verify(pawn, never()).deleteMe();
    }
}
