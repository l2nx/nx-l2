/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ViewerNumbersTest {
    /** Otherwise the rows of bits would grow with every login. */
    @Test
    void take_shouldGiveAReturnedNumberAgain() {
        WorldLoopExtension.runInPass(() -> {
            final ViewerNumbers numbers = new ViewerNumbers();
            final int first = numbers.take();
            final int second = numbers.take();

            numbers.giveBack(first);

            assertThat(numbers.take()).isEqualTo(first).isNotEqualTo(second);
            assertThat(numbers.take()).isEqualTo(2);
        });
    }
}
