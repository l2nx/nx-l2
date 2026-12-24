/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.creature;

import static org.assertj.core.api.Assertions.assertThat;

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
class InvulSkillHolderTest {

    @Nested
    class Instances {
        @Test
        void decreaseInstances_shouldCountDownWhatWasCountedUp() {
            final InvulSkillHolder holder = new InvulSkillHolder(1, 1);

            final List<Integer> actual = WorldLoopExtension.callInPass(
                    () -> List.of(holder.increaseInstances(), holder.decreaseInstances(), holder.decreaseInstances()));

            assertThat(actual).containsExactly(2, 1, 0);
        }
    }
}
