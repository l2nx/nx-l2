/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VitalsTest {
    private final Vitals vitals = new Vitals();

    @ParameterizedTest(name = "{0} of at most 100: {1}")
    @CsvSource({"-1, 0", "0, 0", "0.4, 0.4", "100, 100", "101, 100"})
    void set_shouldStayBetweenZeroAndTheLimit(double value, double expected) {
        WorldLoopExtension.runInPass(() -> {
            vitals.setHp(value, 100);
            vitals.setMp(value, 100);
            vitals.setCp(value, 100);

            assertThat(vitals.hp()).isEqualTo(expected);
            assertThat(vitals.mp()).isEqualTo(expected);
            assertThat(vitals.cp()).isEqualTo(expected);
        });
    }

    @Test
    void isLying_shouldHoldForTheDeadAndForWhoPlaysDead() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(vitals.isLying()).isFalse();
            vitals.setPlayingDead(true);
            assertThat(vitals.isLying()).isTrue();
            assertThat(vitals.isDead()).isFalse();
            vitals.setPlayingDead(false);
            vitals.setDead(true);
            assertThat(vitals.isLying()).isTrue();
        });
    }
}
