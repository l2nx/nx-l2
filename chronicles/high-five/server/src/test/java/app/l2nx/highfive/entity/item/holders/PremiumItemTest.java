/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.holders;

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
class PremiumItemTest {

    @Nested
    class UpdateCount {
        @Test
        void updateCount_shouldReplaceTheCount() {
            final PremiumItem item = new PremiumItem(57, 10, "GM");

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                item.updateCount(3);
                return List.of(item.getItemId(), item.getCount(), item.getSender());
            });

            assertThat(actual).containsExactly(57, 3L, "GM");
        }
    }
}
