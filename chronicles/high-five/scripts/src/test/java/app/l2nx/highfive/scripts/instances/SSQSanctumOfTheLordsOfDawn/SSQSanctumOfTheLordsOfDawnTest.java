/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQSanctumOfTheLordsOfDawn;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQSanctumOfTheLordsOfDawnTest {
    private static final int GUARD = 18834;
    private static final int RUN = 300_001;
    private static final int OPEN_WORLD = 0;

    private final SSQSanctumOfTheLordsOfDawn script = mock(SSQSanctumOfTheLordsOfDawn.class, CALLS_REAL_METHODS);
    private final InstanceWorld world = new InstanceWorld();
    private final Player intruder = mock(Player.class);
    private MockedStatic<InstanceManager> manager;

    @BeforeEach
    void aRunWithAGuardInEachGroup() {
        WorldLoopExtension.runInPass(() -> {
            for (int group = 1; group <= 4; group++) {
                world.setParameter("save_point" + group, List.of(guard(group)));
            }
        });
        final InstanceManager instances = mock(InstanceManager.class);
        when(instances.getWorld(any(Monster.class))).thenReturn(world);
        manager = mockStatic(InstanceManager.class);
        manager.when(InstanceManager::getInstance).thenReturn(instances);
    }

    @AfterEach
    void closeStatics() {
        manager.close();
    }

    @Nested
    class TeleportPlayer {
        @ParameterizedTest(name = "group {0}")
        @CsvSource({
            "1, -75775, 213415, -7120",
            "2, -74959, 209240, -7472",
            "3, -77699, 208905, -7640",
            "4, -79939, 205857, -7888"
        })
        void teleportPlayer_shouldTakeTheIntruderToTheCornerOfTheGroup(int group, int x, int y, int z) {
            when(intruder.getInstanceId()).thenReturn(RUN);

            teleportPlayer(guard(group));

            verify(intruder).teleToLocation(new Location(x, y, z), RUN, 0);
        }

        @Test
        void teleportPlayer_shouldOnlySendTheGuardOnItsRound_whenTheIntruderHasLeftTheRun() {
            when(intruder.getInstanceId()).thenReturn(OPEN_WORLD);
            final Monster guard = guard(1);

            teleportPlayer(guard);

            verify(intruder, never()).teleToLocation(any(ILocational.class), anyInt(), anyInt());
            verify(guard).stopHating(intruder);
            verify(guard).disableCoreAI(false);
        }
    }

    private void teleportPlayer(Monster guard) {
        WorldLoopExtension.runInPass(() -> script.onEvent("teleportPlayer", guard, intruder));
    }

    private static Monster guard(int group) {
        final Monster guard = mock(Monster.class);
        when(guard.getId()).thenReturn(GUARD);
        when(guard.getObjectId()).thenReturn(group);
        when(guard.getInstanceId()).thenReturn(RUN);
        when(guard.asAttackable()).thenReturn(guard);
        return guard;
    }
}
