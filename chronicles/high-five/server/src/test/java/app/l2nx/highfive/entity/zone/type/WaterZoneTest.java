/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WaterZoneTest {
    /** A pet that teleports out of the water with its owner is shown before its zones are known. */
    @Test
    void onExit_shouldShowAgain_whenASummonLeavesTheWater() {
        final Summon pet = mock(Summon.class);
        when(pet.isSummon()).thenReturn(true);
        final WaterZone water = mock(WaterZone.class, Mockito.CALLS_REAL_METHODS);

        try (MockedStatic<Replication> replication = mockStatic(Replication.class)) {
            WorldLoopExtension.runInPass(() -> water.onExit(pet));

            replication.verify(() -> Replication.markChanged(pet, StateChange.APPEARANCE));
        }
    }
}
