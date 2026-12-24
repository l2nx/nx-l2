/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminGrandBossTest {
    private static final long RETURNS_AT = 1_800_000_000_000L;

    /** Orfen is stored as Antharas is, Core and Queen Ant as before. */
    @ParameterizedTest(name = "boss {0}, stored {1}: {2}, its return is shown: {3}")
    @CsvSource({
        "29014, 0, Alive, false",
        "29014, 3, Dead, true",
        "29068, 1, Waiting, false",
        "29068, 3, Dead, true",
        "29006, 1, Dead, true",
        "29001, 0, Alive, false"
    })
    void window_shouldShowWhetherTheBossIsDead_andWhenItReturns(
            int boss, int stored, String shown, boolean showsItsReturn) {
        final Player admin = mock(Player.class);
        final GrandBossManager bosses = mock(GrandBossManager.class);
        when(bosses.getStatus(boss)).thenReturn(stored);
        final StatSet info = new StatSet();
        info.set("respawn_time", RETURNS_AT);
        when(bosses.getStatSet(boss)).thenReturn(info);
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(Player.class), anyString())).thenReturn("%bossStatus% %respawnTime%");
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(anyInt(), any())).thenReturn(null);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<GrandBossManager> manager = mockStatic(GrandBossManager.class);
                    MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
                    MockedStatic<ZoneManager> places = mockStatic(ZoneManager.class)) {
                manager.when(GrandBossManager::getInstance).thenReturn(bosses);
                cache.when(HtmCache::getInstance).thenReturn(pages);
                places.when(ZoneManager::getInstance).thenReturn(zones);
                new AdminGrandBoss().onCommand("admin_grandboss " + boss, admin);
            }
        });

        final ArgumentCaptor<HtmlDialog> window = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(admin).showHtml(window.capture());
        final String text = window.getValue().getHtml();
        assertThat(text).contains("<body>" + shown + " ");
        assertThat(text.contains("Already respawned!")).isNotEqualTo(showsItsReturn);
    }
}
