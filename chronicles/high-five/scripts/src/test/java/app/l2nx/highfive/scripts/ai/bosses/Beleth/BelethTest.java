/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Beleth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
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

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BelethTest {
    private static final int ENTRANCE = 20240001;
    private static final int BELETH = 29118;
    private static final int ALIVE = 0;

    private final Beleth script = mock(Beleth.class, CALLS_REAL_METHODS);
    private final GrandBossManager bosses = mock(GrandBossManager.class);
    private final Door entrance = mock(Door.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<Doors> doors;

    @BeforeEach
    void stubTheWorld() throws ReflectiveOperationException {
        final var minions = Beleth.class.getDeclaredField("minions");
        minions.setAccessible(true);
        minions.set(script, new ArrayList<>());
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());
        doNothing().when(script).cancelQuestTimers(anyString());

        final MockedStatic<GrandBossManager> bossManager = mockStatic(GrandBossManager.class);
        bossManager.when(GrandBossManager::getInstance).thenReturn(bosses);
        statics.add(bossManager);

        final ZoneManager zones = mock(ZoneManager.class);
        final ZoneType hall = mock(ZoneType.class);
        when(zones.getZoneById(anyInt())).thenReturn(hall);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        final DoorData doorData = mock(DoorData.class);
        when(doorData.getDoor(ENTRANCE)).thenReturn(entrance);
        final MockedStatic<DoorData> doorDatas = mockStatic(DoorData.class);
        doorDatas.when(DoorData::getInstance).thenReturn(doorData);
        statics.add(doorDatas);

        doors = mockStatic(Doors.class);
        statics.add(doors);
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void checkAttack_shouldOpenTheEntranceForTheNextRaid_whenNobodyFightsAnyMore() {
        attack();

        WorldLoopExtension.passAfter(Duration.ofMinutes(16));
        checkAttack();

        verify(bosses).setStatus(BELETH, ALIVE);
        doors.verify(() -> Doors.open(entrance));
    }

    @Test
    void checkAttack_shouldLeaveTheRaidAlone_whileItFights() {
        for (int minute = 0; minute < 30; minute++) {
            attack();
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            checkAttack();
        }

        verify(bosses, never()).setStatus(BELETH, ALIVE);
    }

    private void attack() {
        final Attackable beleth = mock(Attackable.class);
        when(beleth.asAttackable()).thenReturn(beleth);
        WorldLoopExtension.runInPass(() -> script.onAttack(beleth, mock(Player.class), 1, false));
    }

    private void checkAttack() {
        WorldLoopExtension.runInPass(() -> script.onEvent("CHECK_ATTACK", null, null));
    }
}
