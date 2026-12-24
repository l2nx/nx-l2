/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Sailren;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.script.Quest;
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
import org.springframework.test.util.ReflectionTestUtils;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SailrenTest {
    private static final int PTEROSAUR = 22199;
    private static final int TREX = 22217;
    private static final byte ALIVE = 0;
    private static final byte IN_FIGHT = 1;

    private final Sailren script = mock(Sailren.class, CALLS_REAL_METHODS);
    private final GlobalVariablesManager variables = mock(GlobalVariablesManager.class);
    private final NoRestartZone lair = mock(NoRestartZone.class);
    private final List<String> timers = new ArrayList<>();
    private final List<Integer> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void stubTheWorld() {
        doAnswer(start -> timers.add(start.getArgument(0)))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(script).cancelQuestTimer(anyString(), any(), any());

        final MockedStatic<GlobalVariablesManager> variablesManager = mockStatic(GlobalVariablesManager.class);
        variablesManager.when(GlobalVariablesManager::getInstance).thenReturn(variables);
        statics.add(variablesManager);

        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt(), any())).thenReturn(lair);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        statics.add(mockStatic(Quest.class, call -> {
            if (call.getMethod().getName().equals("addSpawn")) {
                spawned.add(call.getArgument(0));
                return mock(Npc.class);
            }
            return RETURNS_DEFAULTS.answer(call);
        }));
    }

    @AfterEach
    void closeStatics() {
        ReflectionTestUtils.setField(Sailren.class, "raidStatus", ALIVE);
        statics.forEach(MockedStatic::close);
    }

    @Test
    void onDeathOfSailren_shouldRecordTheReturn_whenNoPlayerInTheZoneKilledIt() {
        WorldLoopExtension.runInPass(() -> die(mock(Creature.class)));

        verify(variables).set(eq("SailrenRespawn"), anyLong());
        assertThat(timers).contains("CLEAR_STATUS", "TIME_OUT");
    }

    @Test
    void onKill_shouldSendTheNextMonster_whenThePlayerStandsOutsideTheZone() {
        final Npc pterosaur = pterosaur();
        when(lair.isInsideZone(pterosaur)).thenReturn(true);
        ReflectionTestUtils.setField(Sailren.class, "raidStatus", IN_FIGHT);

        WorldLoopExtension.runInPass(() -> script.onKill(pterosaur, mock(Player.class), false));

        assertThat(spawned).containsExactly(TREX);
    }

    /** They live all over the island. */
    @Test
    void onKill_shouldLeaveTheRaidAlone_whenTheBeastStoodOutsideTheLair() {
        ReflectionTestUtils.setField(Sailren.class, "raidStatus", IN_FIGHT);

        WorldLoopExtension.runInPass(() -> script.onKill(pterosaur(), mock(Player.class), false));

        assertThat(spawned).isEmpty();
    }

    @Test
    void onKill_shouldBeginNothing_whenNoRaidIsOn() {
        final Npc pterosaur = pterosaur();
        when(lair.isInsideZone(pterosaur)).thenReturn(true);

        WorldLoopExtension.runInPass(() -> script.onKill(pterosaur, mock(Player.class), false));

        assertThat(spawned).isEmpty();
    }

    private static Npc pterosaur() {
        final Npc pterosaur = mock(Npc.class);
        when(pterosaur.getId()).thenReturn(PTEROSAUR);
        return pterosaur;
    }

    private void die(Creature killer) {
        script.onDeathOfSailren(new OnCreatureDeath(killer, mock(Npc.class)));
    }
}
