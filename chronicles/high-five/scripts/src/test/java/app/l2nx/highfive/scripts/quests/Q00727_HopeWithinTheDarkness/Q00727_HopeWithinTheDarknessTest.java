/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

// The constructor registers the quest with the script engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00727_HopeWithinTheDarknessTest {
    private final Q00727_HopeWithinTheDarkness quest = mock(Q00727_HopeWithinTheDarkness.class, CALLS_REAL_METHODS);

    @ParameterizedTest(name = "{1}")
    @CsvSource({"36562, knight", "36563, ranger", "36564, mage", "36565, warrior"})
    void onKill_shouldEndTheDefence_whoeverOfTheFourDies(int npcId, String name) {
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(quest).cancelQuestTimer(anyString(), any(), any());
        final Npc defended = mock(Npc.class);
        when(defended.getId()).thenReturn(npcId);

        try (MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class)) {
            instances.when(InstanceManager::getInstance).thenReturn(mock(InstanceManager.class));
            WorldLoopExtension.runInPass(() -> quest.onKill(defended, null, false));
        }

        verify(quest).startQuestTimer(eq("suicide"), anyLong(), eq(defended), any());
    }
}
