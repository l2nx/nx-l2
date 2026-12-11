/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.holders.player.Couple;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.world.CoupleRepository;
import app.l2nx.highfive.repository.world.model.CoupleRow;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CoupleManagerTest {
    private final CoupleRepository repository = mock(CoupleRepository.class);

    @Nested
    class GetCouples {
        @Test
        void getCouples_shouldReturnACopy_whenCouplesAreLoadedAfterwards() {
            when(repository.findAll())
                    .thenReturn(List.of(new CoupleRow(1, 268_435_456, 268_435_457, Instant.EPOCH, null)));

            final List<Couple> actual = WorldLoopExtension.callInPass(() -> {
                final CoupleManager manager = new CoupleManager(repository);
                manager.load();
                final List<Couple> couples = manager.getCouples();
                manager.load();
                return couples;
            });

            assertThat(actual).hasSize(1);
        }

        @Test
        void getCouples_shouldBeReadOnly() {
            final Couple couple = mock(Couple.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> new CoupleManager(repository).getCouples().add(couple)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
