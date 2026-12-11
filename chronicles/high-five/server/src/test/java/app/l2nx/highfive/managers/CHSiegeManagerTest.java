/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.residence.SiegableClanHallStateRepository;
import app.l2nx.highfive.repository.siege.ClanHallSiegeAttackerRepository;
import app.l2nx.highfive.repository.siege.FlagWarAttackerRepository;
import app.l2nx.highfive.repository.siege.RainbowSpringsAttackerRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CHSiegeManagerTest {
    private static final int HALL = 35;

    @Nested
    class GetConquerableHalls {
        @Test
        void getConquerableHalls_shouldBeReadOnly() {
            final SiegableHall hall = mock(SiegableHall.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager().getConquerableHalls().put(HALL, hall)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private static CHSiegeManager manager() {
        return new CHSiegeManager(
                mock(SiegableClanHallStateRepository.class),
                mock(ClanHallSiegeAttackerRepository.class),
                mock(FlagWarAttackerRepository.class),
                mock(RainbowSpringsAttackerRepository.class));
    }
}
