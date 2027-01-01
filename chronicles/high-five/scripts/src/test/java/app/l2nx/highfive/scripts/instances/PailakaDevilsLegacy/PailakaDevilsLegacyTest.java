/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.PailakaDevilsLegacy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PailakaDevilsLegacyTest {
    private static final int DUNGEON = 44;
    private static final int RUN = 300_001;
    private static final Location ENTRANCE = new Location(76_427, -219_045, -3_780);

    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final PailakaDevilsLegacy script = mock(PailakaDevilsLegacy.class, CALLS_REAL_METHODS);
    private final Player player = mock(Player.class);
    private final Attackable lematan = mock(Attackable.class);
    private final List<Runnable> timers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(RUN);
        when(instance.getTemplateId()).thenReturn(DUNGEON);
        final InstanceWorld run = new InstanceWorld();
        WorldLoopExtension.runInPass(() -> {
            run.setInstance(instance);
            run.setParameter("lematanNpc", lematan);
        });
        final InstanceManager manager = mock(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        when(manager.getWorld(player)).thenReturn(run);
        when(manager.getWorld(lematan)).thenReturn(run);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(player.getInstanceId()).thenReturn(RUN);
        doAnswer(call ->
                        timers.add(() -> script.onEvent(call.getArgument(0), call.getArgument(2), call.getArgument(3))))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
    }

    @AfterEach
    void close() {
        managers.close();
    }

    @Test
    void water_shouldBringThePlayerBackToTheEntrance_insideTheRun() {
        enterTheWater();
        fireTheTimer();

        verify(player).teleToLocation(eq(ENTRANCE), eq(RUN), anyInt());
    }

    @Test
    void water_shouldLeaveAlone_whoIsInTheOpenWorldByThen() {
        enterTheWater();
        when(player.getInstanceId()).thenReturn(0);
        fireTheTimer();

        verify(player, never()).teleToLocation(any(ILocational.class));
        verify(player, never()).teleToLocation(any(ILocational.class), anyInt(), anyInt());
    }

    /** What was dealt to him on the ground counts for the drop and the experience. */
    @Test
    void lematan_shouldEndTheHateAlone_whenHeGoesOnWithTheFightOnHisShip() {
        when(lematan.asAttackable()).thenReturn(lematan);
        when(lematan.getVariables()).thenReturn(new NpcVariables());
        when(lematan.getSpawn()).thenReturn(mock(Spawn.class));

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<Quest> spawns = mockStatic(Quest.class);
                    MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
                skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
                spawns.when(() -> Quest.addSpawn(
                                anyInt(), any(IPositionable.class), anyBoolean(), anyLong(), anyBoolean(), anyInt()))
                        .thenReturn(mock(Npc.class));
                script.onEvent("LEMATAN_TELEPORT", lematan, null);
            }
        });

        verify(lematan).stopHatingEverybody();
        verify(lematan, never()).clearAggroList();
        verify(lematan).teleToLocation(any(ILocational.class), eq(RUN), anyInt());
    }

    private void enterTheWater() {
        WorldLoopExtension.runInPass(() -> script.onEnterZone(player, mock(ZoneType.class)));
    }

    private void fireTheTimer() {
        WorldLoopExtension.runInPass(timers.getFirst());
    }
}
