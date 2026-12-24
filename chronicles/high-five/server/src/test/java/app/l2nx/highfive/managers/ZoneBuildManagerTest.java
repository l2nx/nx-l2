/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({WorldLoopExtension.class, BackgroundTasksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(BackgroundTasksExtension.LOCK)
class ZoneBuildManagerTest {
    @Test
    void buildZone_shouldLeaveTheFileToAnotherThread() {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn("Builder");
        final ZoneBuildManager zones = new ZoneBuildManager();
        // Adding one the usual way opens the window of the builder.
        ReflectionTestUtils.setField(
                zones, "playerLocations", new Int2ObjectOpenHashMap<>(Map.of(0, List.of(new Location(1, 2, 3)))));

        WorldLoopExtension.runInPass(() -> zones.buildZone(player));

        assertThat(BackgroundTasksExtension.pending()).hasSize(1);
        verify(player, never()).sendMessage(anyString());
    }
}
