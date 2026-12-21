/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.Receivers;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DoorTest {
    @Nested
    class BroadcastStatusUpdate {
        @Test
        void broadcastStatusUpdate_shouldWaitWithWhatEveryViewerSees() {
            final ChangedState viewers = new ChangedState();
            final Door door = mock(Door.class);
            when(door.changedState(Receivers.VIEWERS)).thenReturn(viewers);
            doCallRealMethod().when(door).broadcastStatusUpdate();

            final boolean waiting = WorldLoopExtension.callInPass(() -> {
                door.broadcastStatusUpdate();
                return !viewers.isEmpty();
            });

            assertThat(waiting).isTrue();
        }
    }
}
