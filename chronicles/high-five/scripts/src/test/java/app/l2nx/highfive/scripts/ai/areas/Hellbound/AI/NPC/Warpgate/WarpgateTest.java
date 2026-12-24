/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Warpgate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
class WarpgateTest {
    private static final int HELLBOUND = 40_101;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Movements movements = mock(Movements.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);
    private final ScriptZone hellbound = mock(ScriptZone.class);
    private final ListenersContainer listeners = new ListenersContainer();
    private MockedStatic<ZoneManager> zones;
    private ScriptPlay play;
    private Player stranger;

    @BeforeEach
    void aStrangerToHellbound() {
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(HELLBOUND)).thenReturn(hellbound);
        when(hellbound.addListener(any())).thenAnswer(call -> listeners.addListener(call.getArgument(0)));
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        final Quests quests = mock(Quests.class);
        when(quests.of(any(), any())).thenReturn(mock(QuestProgress.class));
        play = new ScriptPlay(new Warpgate(quests, mock(Items.class), ScriptPlay.timers(), movements, new Hellbound()));
        stranger = play.player();
        WorldLoopExtension.runInPass(() -> Lives.begin(stranger));
    }

    @AfterEach
    void closeStatics() {
        play.close();
        ships.close();
        zones.close();
    }

    /** Who goes overboard is still in the zone, and nothing tells the script: it asks again until one or the other ends. */
    @ParameterizedTest(
            name = "in the zone {0}, on board {1}, the ferry is there {2}: sent back {3}, and a second later {4}")
    @CsvSource({
        "true, false, false, true, true",
        "true, true, true, false, true",
        "true, true, false, true, true",
        "false, false, false, false, false",
        "false, true, true, false, false"
    })
    void stranger_shouldBeSentBack_onceItIsOnNoFerry(
            boolean inside, boolean aboard, boolean ferryIsThere, boolean sentBack, boolean lateron) {
        final Vehicle ferry = mock(Vehicle.class);
        when(hellbound.isCharacterInZone(stranger)).thenReturn(inside);
        ships.when(() -> Vehicle.isStillAboard(stranger)).thenCallRealMethod();
        ships.when(() -> Vehicle.isAboard(stranger)).thenReturn(aboard);
        ships.when(() -> Vehicle.of(stranger)).thenReturn(ferry);
        when(ferry.isWith(stranger)).thenReturn(ferryIsThere);
        final ZoneType zone = hellbound;
        WorldLoopExtension.runInPass(() -> listeners
                .getListeners(EventType.ON_CREATURE_ZONE_ENTER)
                .forEach(listener -> listener.executeEvent(new OnCreatureZoneEnter(stranger, zone), null)));

        play.pass(Duration.ofSeconds(1));
        verify(movements, sentBack ? times(1) : never()).teleportNear(eq(stranger), any());

        // Overboard.
        ships.when(() -> Vehicle.isAboard(stranger)).thenReturn(false);
        play.pass(Duration.ofSeconds(1));
        verify(movements, lateron ? times(1) : never()).teleportNear(eq(stranger), any());
    }
}
