/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.QueenShyeed;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.managers.ZoneManager;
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

/** The monsters of the nest are stronger as long as the queen lives. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QueenShyeedTest {
    private static final int MONSTERS = 200103;

    private final QueenShyeed script = mock(QueenShyeed.class, CALLS_REAL_METHODS);
    private final EffectZone monsters = mock(EffectZone.class);
    private final Npc queen = mock(Npc.class);
    private final GlobalVariablesManager variables = mock(GlobalVariablesManager.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void setUp() {
        doNothing().when(script).startQuestTimer(anyString(), anyLong(), any(), any());
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt(), eq(EffectZone.class)))
                .thenAnswer(call -> call.<Integer>getArgument(0) == MONSTERS ? monsters : mock(EffectZone.class));
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);
        final MockedStatic<GlobalVariablesManager> globals = mockStatic(GlobalVariablesManager.class);
        globals.when(GlobalVariablesManager::getInstance).thenReturn(variables);
        statics.add(globals);
        statics.add(mockStatic(
                Quest.class,
                call -> call.getMethod().getReturnType() == Npc.class
                        ? queen
                        : zeroOrNull(call.getMethod().getReturnType())));
    }

    private static Object zeroOrNull(Class<?> type) {
        if (type == boolean.class) {
            return false;
        }
        return type == int.class ? 0 : null;
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void onActivate_shouldStrengthenTheMonsters_whenTheQueenLives() {
        WorldLoopExtension.runInPass(script::onActivate);

        verify(monsters).setEnabled(true);
    }

    @Test
    void onActivate_shouldLeaveThemAsTheyAre_whenSheIsDeadSinceBeforeTheRestart() {
        when(variables.getLong(anyString(), anyLong()))
                .thenReturn(WorldLoopExtension.WALL_START.plusSeconds(3_600).toEpochMilli());

        WorldLoopExtension.runInPass(script::onActivate);

        verify(monsters, never()).setEnabled(true);
    }

    @Test
    void onKill_shouldWeakenThem_andTheNextQueenStrengthensThemAgain() {
        WorldLoopExtension.runInPass(() -> script.onKill(queen, mock(Player.class), false));
        verify(monsters).setEnabled(false);

        WorldLoopExtension.runInPass(() -> script.onEvent("respawn", null, null));
        verify(monsters).setEnabled(true);
    }

    @Test
    void onEvent_shouldWeakenThem_whenTheQueenGoesUnbeaten() {
        WorldLoopExtension.runInPass(() -> script.onEvent("despawn", queen, null));

        verify(monsters).setEnabled(false);
    }
}
