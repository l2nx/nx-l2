/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.admin.view.ZoneBordersShown.Edge;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.zone.ZoneForm;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.form.ZoneNPoly;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminZoneTest {
    private static final int HEIGHT = -3500;

    private final Player gameMaster = mock(Player.class);
    private final ZoneManager zones = mock(ZoneManager.class);
    private final HtmCache pages = mock(HtmCache.class);
    private MockedStatic<ZoneManager> zoneBridge;
    private MockedStatic<HtmCache> pageBridge;

    @BeforeEach
    void standInTheZones() {
        when(gameMaster.getX()).thenReturn(10);
        when(gameMaster.getY()).thenReturn(20);
        when(gameMaster.getZ()).thenReturn(HEIGHT);
        when(pages.getHtm(any(), anyString())).thenReturn("<html></html>");
        zoneBridge = mockStatic(ZoneManager.class);
        zoneBridge.when(ZoneManager::getInstance).thenReturn(zones);
        pageBridge = mockStatic(HtmCache.class);
        pageBridge.when(HtmCache::getInstance).thenReturn(pages);
    }

    @AfterEach
    void releaseManagers() {
        zoneBridge.close();
        pageBridge.close();
    }

    @Nested
    class ZoneVisual {
        @Test
        void onCommand_shouldDrawEveryEdgeAndLayNoItem_whenAnEdgeIsVeryLong() {
            final ZoneType hellbound = zone(new ZoneNPoly(
                    new int[] {-32768, 32768, 32768, -32768},
                    new int[] {229376, 229376, 262143, 262143},
                    -30000,
                    30000));
            when(zones.getZoneById(40101)).thenReturn(hellbound);

            try (MockedStatic<GroundItem> items = mockStatic(GroundItem.class)) {
                run("admin_zone_visual 40101");
                items.verifyNoInteractions();
            }

            assertShown(
                    new Edge(-32768, 229376, 32768, 229376),
                    new Edge(32768, 229376, 32768, 262143),
                    new Edge(32768, 262143, -32768, 262143),
                    new Edge(-32768, 262143, -32768, 229376));
        }

        @Test
        void onCommand_shouldDrawZonesAndTerritories_whenAllAreAskedFor() {
            final ZoneType zone = zone(new ZoneCuboid(0, 10, 0, 20, -100, 100));
            when(zones.getZones(gameMaster)).thenReturn(List.of(zone));
            when(zones.getSpawnTerritories(gameMaster))
                    .thenReturn(List.of(new NpcSpawnTerritory("territory", new ZoneCuboid(5, 6, 7, 8, -100, 100))));

            run("admin_zone_visual all");

            assertShown(
                    new Edge(0, 0, 10, 0),
                    new Edge(10, 0, 10, 20),
                    new Edge(10, 20, 0, 20),
                    new Edge(0, 20, 0, 0),
                    new Edge(5, 7, 6, 7),
                    new Edge(6, 7, 6, 8),
                    new Edge(6, 8, 5, 8),
                    new Edge(5, 8, 5, 7));
        }
    }

    @Nested
    class ZoneVisualClear {
        @Test
        void onCommand_shouldShowNoEdge() {
            run("admin_zone_visual_clear");

            assertShown();
        }
    }

    private void assertShown(Edge... edges) {
        verify(gameMaster).tell(new ZoneBordersShown(10, 20, HEIGHT, List.of(edges)));
    }

    private static ZoneType zone(ZoneForm form) {
        return WorldLoopExtension.callInPass(() -> {
            final ZoneType zone = new ScriptZone(1);
            zone.setZone(form);
            return zone;
        });
    }

    private void run(String command) {
        WorldLoopExtension.runInPass(() -> new AdminZone().onCommand(command, gameMaster));
    }
}
