/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.npc;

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
class WalkInfoTest {

    @Nested
    class StateFlags {
        @Test
        void setters_shouldToggleEachFlagOnItsOwn() {
            final WalkInfo walk = new WalkInfo("route");

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                walk.setBlocked(true);
                walk.setStoppedByAttack(true);
                walk.setBlocked(false);
                return List.of(walk.isBlocked(), walk.isSuspended(), walk.isStoppedByAttack());
            });

            assertThat(actual).containsExactly(false, false, true);
        }
    }

    @Nested
    class ToString {
        @Test
        void toString_shouldReadFieldsOnly_whenCalledOffTheLoop() {
            final WalkInfo walk = new WalkInfo("route");

            final String actual = walk.toString();

            assertThat(actual).startsWith("WalkInfo [routeName=route").contains("blocked=false");
        }
    }
}
