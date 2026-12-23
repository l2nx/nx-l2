/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.combat.Hostility;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeFlagStatusTest {
    @ParameterizedTest(name = "advanced {0}: {1} left")
    @CsvSource({"false, 900", "true, 950"})
    void reduceHp_shouldTakeHalf_offAnAdvancedHeadquarters(boolean advanced, double expected) {
        final SiegeFlag flag = mock(SiegeFlag.class);
        when(flag.getMaxHp()).thenReturn(1_000);
        final Vitals vitals = new Vitals();
        when(flag.vitals()).thenReturn(vitals);
        when(flag.isAdvancedHeadquarter()).thenReturn(advanced);

        final double left = WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<Hostility> hostility = mockStatic(Hostility.class);
                    MockedStatic<StatChanges> _ = mockStatic(StatChanges.class)) {
                hostility.when(() -> Hostility.takesDamage(flag)).thenReturn(true);
                final SiegeFlagStatus status = new SiegeFlagStatus(flag);
                when(flag.getStatus()).thenReturn(status);
                flag.vitals().setHp(1_000, 1_000);

                status.reduceHp(100, null);

                return status.getCurrentHp();
            }
        });

        assertThat(left).isEqualTo(expected);
    }
}
