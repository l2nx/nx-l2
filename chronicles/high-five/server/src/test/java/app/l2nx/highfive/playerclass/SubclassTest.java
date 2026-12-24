/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass;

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
class SubclassTest {
    private static final int CLASS_ID = 2;

    @Nested
    class Accessors {
        @Test
        void constructor_shouldKeepTheStoredValues() {
            final Subclass subClass = new Subclass(CLASS_ID, 1000L, 50, (byte) 45, 3);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> List.of(
                    subClass.getId(),
                    subClass.getExp(),
                    subClass.getSp(),
                    subClass.getLevel(),
                    subClass.getClassIndex()));

            assertThat(actual).containsExactly(CLASS_ID, 1000L, 50L, (byte) 45, 3);
        }

        @Test
        void setSp_shouldReplaceTheSp() {
            final Subclass subClass = new Subclass(CLASS_ID, 1000L, 50, (byte) 45, 3);

            final long actual = WorldLoopExtension.callInPass(() -> {
                subClass.setSp(70L);
                return subClass.getSp();
            });

            assertThat(actual).isEqualTo(70L);
        }
    }
}
