/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RebirthManagerTest {
    private final RebirthManager manager = new RebirthManager();

    @Nested
    class GetSelectedSkills {
        @Test
        void getSelectedSkills_shouldReturnChangeableList_whenNothingIsStored() {
            final Player player = mock(Player.class);
            when(player.getRebirthSkillIds()).thenReturn(List.of());

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> manager.getSelectedSkills(player));
            actual.add(1204);

            assertThat(actual).containsExactly(1204);
        }
    }
}
