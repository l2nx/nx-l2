/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.conquerablehalls.FortressOfResistance.FortressOfResistance;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortressOfResistanceTest {
    private final List<Spawn> spawns = List.of(mock(Spawn.class), mock(Spawn.class), mock(Spawn.class));
    private final FortressOfResistance siege = mock(FortressOfResistance.class, CALLS_REAL_METHODS);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(siege, "nurkas", spawns);
        ReflectionTestUtils.setField(siege, "damageToNurka", new HashMap<>());
    }

    @ParameterizedTest(name = "a roll of {0}: place {1}")
    @CsvSource({"0, 0", "29, 0", "30, 1", "69, 1", "70, 2", "99, 2"})
    void nurka_shouldComeToOneOfHisThreePlaces(int roll, int place) {
        try (MockedStatic<Quest> dice = mockStatic(Quest.class)) {
            dice.when(() -> Quest.getRandom(100)).thenReturn(roll);
            WorldLoopExtension.runInPass(() -> ReflectionTestUtils.invokeMethod(siege, "onSiegeStarts"));
        }

        for (int i = 0; i < spawns.size(); i++) {
            // A spawn whose respawn is off brings nobody, not even at its start.
            final InOrder order = inOrder(spawns.get(i));
            order.verify(spawns.get(i), times(i == place ? 1 : 0)).startRespawn();
            order.verify(spawns.get(i), times(i == place ? 1 : 0)).init();
        }
    }

    @Test
    void nurka_shouldLeaveWithTheSiege() {
        final Npc nurka = mock(Npc.class);
        when(spawns.get(1).getLastSpawn()).thenReturn(nurka);

        try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
            pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
            WorldLoopExtension.runInPass(() -> ReflectionTestUtils.invokeMethod(siege, "onSiegeEnds"));
        }

        verify(spawns.get(1)).stopRespawn();
        verify(nurka).deleteMe();
    }
}
