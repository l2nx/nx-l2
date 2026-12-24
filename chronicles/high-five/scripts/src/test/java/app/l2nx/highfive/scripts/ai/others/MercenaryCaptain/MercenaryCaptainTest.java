/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.MercenaryCaptain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MercenaryCaptainTest {
    private final MercenaryCaptain script = mock(MercenaryCaptain.class, CALLS_REAL_METHODS);
    private final Npc captain = mock(Npc.class);

    @Test
    void onSpawn_shouldLetTheCaptainShoutFromTimeToTime() {
        doNothing().when(script).startQuestTimer(eq("say"), anyLong(), any(), isNull(), eq(true));

        WorldLoopExtension.runInPass(() -> script.onSpawn(captain));

        verify(script).startQuestTimer(eq("say"), anyLong(), eq(captain), isNull(), eq(true));
    }

    @Test
    void onEvent_shouldEndTheTimer_whenTheCaptainIsGoneWithTheOwnerOfItsCastle() {
        when(captain.isDecayed()).thenReturn(true);
        doNothing().when(script).cancelQuestTimer("say", captain, null);

        WorldLoopExtension.runInPass(() -> script.onEvent("say", captain, null));

        verify(script).cancelQuestTimer("say", captain, null);
        verify(captain, never()).say(any(), any());
    }
}
