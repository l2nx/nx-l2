/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PetitionManagerTest {
    private final PetitionManager manager = new PetitionManager();
    private MockedStatic<AdminData> admins;

    @BeforeEach
    void stubWorld() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        admins = mockStatic(AdminData.class);
        admins.when(AdminData::getInstance).thenReturn(mock(AdminData.class));
    }

    @AfterEach
    void releaseWorld() {
        admins.close();
    }

    @Nested
    class CompletePetition {
        @Test
        void completePetition_shouldMoveThePetitionToTheCompleted_whenItIsPending() {
            final Player petitioner = mock(Player.class);
            when(petitioner.getObjectId()).thenReturn(268_435_456);
            when(petitioner.getName()).thenReturn("Petitioner");

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final int petitionId = manager.submitPetition(petitioner, "Stuck in a wall", 1);
                final boolean completed = manager.completePetition(petitionId);
                return List.of(
                        completed, manager.getPendingPetitionCount(), manager.getPlayerTotalPetitionCount(petitioner));
            });

            assertThat(actual).containsExactly(true, 0, 1);
        }
    }
}
