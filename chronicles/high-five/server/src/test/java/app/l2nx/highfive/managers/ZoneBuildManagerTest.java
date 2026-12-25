/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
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
    private final Player player = mock(Player.class);

    @BeforeEach
    void nameTheBuilder() {
        when(player.getName()).thenReturn("Builder");
    }

    @Test
    void buildZone_shouldLeaveTheFileToAnotherThread() {
        final ZoneBuildManager zones = zonesOf(3);

        WorldLoopExtension.runInPass(() -> zones.buildZone(player));

        assertThat(BackgroundTasksExtension.pending()).hasSize(1);
        verify(player, never()).sendMessage(anyString());
    }

    /** The server would not start with it. */
    @Test
    void buildZone_shouldWriteNoFile_whenThePointsMakeNoZone() {
        final ZoneBuildManager zones = zonesOf(2);

        WorldLoopExtension.runInPass(() -> zones.buildZone(player));

        assertThat(BackgroundTasksExtension.pending()).isEmpty();
        verify(player).sendMessage(contains("three points"));
    }

    private static ZoneBuildManager zonesOf(int points) {
        final ZoneBuildManager zones = new ZoneBuildManager();
        // Adding one the usual way opens the window of the builder.
        ReflectionTestUtils.setField(
                zones,
                "playerLocations",
                new Int2ObjectOpenHashMap<>(Map.of(0, Collections.nCopies(points, new Location(1, 2, 3)))));
        return zones;
    }
}
