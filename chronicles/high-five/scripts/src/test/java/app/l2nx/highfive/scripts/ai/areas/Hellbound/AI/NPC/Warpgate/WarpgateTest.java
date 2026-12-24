/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Warpgate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.ZoneManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class WarpgateTest {
    private static final int HELLBOUND = 40_101;

    private final Warpgate warpgate = mock(Warpgate.class, CALLS_REAL_METHODS);
    private final Player player = mock(Player.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);
    private final ScriptZone hellbound = mock(ScriptZone.class);
    private MockedStatic<ZoneManager> zones;

    @BeforeEach
    void aStrangerToHellbound() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(HELLBOUND)).thenReturn(hellbound);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        doNothing().when(warpgate).startQuestTimer(anyString(), anyLong(), any(), any());
    }

    @AfterEach
    void closeStatics() {
        ships.close();
        zones.close();
    }

    /** Who goes overboard is still in the zone, and nothing tells the script: it asks again until one or the other ends. */
    @ParameterizedTest(name = "in the zone {0}, on board {1}, the ferry is there {2}: taken away {3}, asked again {4}")
    @CsvSource({
        "true, false, false, true, false",
        "true, true, true, false, true",
        "true, true, false, true, false",
        "false, false, false, false, false",
        "false, true, true, false, false"
    })
    void stranger_shouldBeTakenAway_onceItIsOnNoFerry(
            boolean inside, boolean aboard, boolean ferryIsThere, boolean takenAway, boolean askedAgain) {
        warpgate.onEnterZone(player, hellbound);
        final Vehicle ferry = mock(Vehicle.class);
        when(hellbound.isCharacterInZone(player)).thenReturn(inside);
        ships.when(() -> Vehicle.isAboard(player)).thenReturn(aboard);
        ships.when(() -> Vehicle.of(player)).thenReturn(ferry);
        when(ferry.isWith(player)).thenReturn(ferryIsThere);

        warpgate.onEvent("TELEPORT", null, player);

        verify(player, takenAway ? times(1) : never()).teleToLocation(any(Location.class), anyBoolean());
        verify(warpgate, times(askedAgain ? 2 : 1)).startQuestTimer(eq("TELEPORT"), eq(1_000L), eq(null), eq(player));
    }
}
