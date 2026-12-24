/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.penalty;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.Skills;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LoadPenaltyTest {
    private static final int MOST = 1_000;

    private final Player player = mock(Player.class);

    @Test
    void refresh_shouldAskForTheLoad_alsoWithinOneStep() {
        when(player.getMaxLoad()).thenReturn(MOST);

        assertHeld(MOST, false);
        assertHeld(MOST + 1, true);
        assertHeld(MOST + 500, true);
        assertHeld(MOST, false);
        assertHeld(0, false);
    }

    private void assertHeld(int load, boolean held) {
        clearInvocations(player);
        when(player.getCurrentLoad()).thenReturn(load);
        final SkillData data = mock(SkillData.class);
        when(data.getSkill(anyInt(), anyInt())).thenReturn(mock(Skill.class));
        try (MockedStatic<Skills> skills = mockStatic(Skills.class);
                MockedStatic<SkillData> datas = mockStatic(SkillData.class)) {
            datas.when(SkillData::getInstance).thenReturn(data);
            WorldLoopExtension.runInPass(() -> LoadPenalty.refresh(player));
        }
        verify(player).setOverloaded(held);
    }
}
