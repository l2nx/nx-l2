/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfNaia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TowerOfNaiaTest {
    private static final int ELPY = 25604;
    private static final Duration LONGEST_WAIT = Duration.ofHours(60);

    private final TowerOfNaia script = mock(TowerOfNaia.class, CALLS_REAL_METHODS);
    private final Map<String, Object> variables = new HashMap<>();
    private final List<Integer> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void stubTheWorld() {
        final GlobalVariablesManager stored = mock(GlobalVariablesManager.class);
        doAnswer(set -> variables.put(set.getArgument(0), set.getArgument(1)))
                .when(stored)
                .set(anyString(), anyLong());
        when(stored.getLong(anyString(), anyLong()))
                .thenAnswer(get -> variables.getOrDefault(get.<String>getArgument(0), get.getArgument(1)));
        final MockedStatic<GlobalVariablesManager> manager = mockStatic(GlobalVariablesManager.class);
        manager.when(GlobalVariablesManager::getInstance).thenReturn(stored);
        statics.add(manager);

        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt())).thenReturn(mock(ZoneType.class));
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        final MockedStatic<DoorData> doorData = mockStatic(DoorData.class);
        doorData.when(DoorData::getInstance).thenReturn(mock(DoorData.class));
        statics.add(doorData);
        statics.add(mockStatic(Doors.class));
        statics.add(mockStatic(Quest.class, call -> {
            if (call.getMethod().getName().equals("addSpawn")) {
                spawned.add(call.getArgument(0));
                return mock(Npc.class);
            }
            if (call.getMethod().getName().equals("getRandom") && (call.getArguments().length == 2)) {
                return call.getArgument(1);
            }
            return RETURNS_DEFAULTS.answer(call);
        }));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void onKill_shouldBringTheElpyBackWithoutARestart() {
        final Npc elpy = mock(Npc.class);
        when(elpy.getId()).thenReturn(ELPY);

        WorldLoopExtension.runInPass(() -> script.onKill(elpy, mock(Player.class), false));
        assertThat(spawned).doesNotContain(ELPY);
        WorldLoopExtension.passAfter(LONGEST_WAIT);

        assertThat(spawned).containsOnlyOnce(ELPY);
    }
}
