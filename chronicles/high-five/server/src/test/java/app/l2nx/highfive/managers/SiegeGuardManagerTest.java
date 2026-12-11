/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeGuardManagerTest {
    @Nested
    class GetSiegeGuardSpawn {
        @Test
        void getSiegeGuardSpawn_shouldBeReadOnly() {
            final SiegeGuardManager manager = new SiegeGuardManager(mock(Castle.class));
            final Spawn spawn = mock(Spawn.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getSiegeGuardSpawn().add(spawn)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
