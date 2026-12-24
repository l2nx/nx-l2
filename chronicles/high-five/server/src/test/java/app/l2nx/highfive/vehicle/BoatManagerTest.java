/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Vehicle;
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
class BoatManagerTest {
    private final BoatManager manager = new BoatManager();

    @Nested
    class HoldDock {
        @Test
        void dockBusy_shouldBeTrue_whenABoatHoldsTheRuneHarbor() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manager.holdDock(boat(1), BoatManager.RUNE_HARBOR);
                return manager.dockBusy(BoatManager.RUNE_HARBOR);
            });

            assertThat(actual).isTrue();
        }

        @Test
        void dockBusy_shouldStayTrue_whenOneOfTwoHoldersReleases() {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Vehicle first = boat(1);
                manager.holdDock(first, BoatManager.GLUDIN_HARBOR);
                manager.holdDock(boat(2), BoatManager.GLUDIN_HARBOR);
                manager.releaseDock(first);
                return manager.dockBusy(BoatManager.GLUDIN_HARBOR);
            });

            assertThat(actual).isTrue();
        }
    }

    private static Vehicle boat(int objectId) {
        final Vehicle boat = mock(Vehicle.class);
        when(boat.getObjectId()).thenReturn(objectId);
        return boat;
    }
}
