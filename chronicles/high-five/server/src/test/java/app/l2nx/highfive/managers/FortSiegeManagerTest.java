/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.siege.FortSiegeClanRepository;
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
class FortSiegeManagerTest {
    private final FortSiegeManager manager = new FortSiegeManager(mock(FortSiegeClanRepository.class));

    @Nested
    class GetSieges {
        @Test
        void getSieges_shouldReturnACopy_whenASiegeIsAddedAfterwards() {
            final FortSiege first = mock(FortSiege.class);

            final List<FortSiege> actual = WorldLoopExtension.callInPass(() -> {
                manager.addSiege(first);
                final List<FortSiege> sieges = manager.getSieges();
                manager.addSiege(mock(FortSiege.class));
                return sieges;
            });

            assertThat(actual).containsExactly(first);
        }

        @Test
        void getSieges_shouldBeReadOnly() {
            final FortSiege siege = mock(FortSiege.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getSieges().add(siege)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
