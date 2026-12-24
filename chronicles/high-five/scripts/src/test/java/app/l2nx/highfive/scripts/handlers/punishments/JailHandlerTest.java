/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.punishments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.EntryPlace;
import java.time.Duration;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class JailHandlerTest {
    @Test
    void onStart_shouldShowThePage_whenTheJailHasNoReason() {
        final Player player = mock(Player.class);
        final PunishmentTask flood = mock(PunishmentTask.class);
        doAnswer(call -> {
                    call.<Consumer<Player>>getArgument(0).accept(player);
                    return null;
                })
                .when(flood)
                .forEachOnlinePlayer(any());
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(eq(player), any())).thenReturn("<html>Why: %reason%. By: %punishedBy%.</html>");
        // Its constructor listens to every login.
        final JailHandler handler = mock(JailHandler.class, CALLS_REAL_METHODS);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
                    MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                handler.onStart(flood);
            }
        });

        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player).showHtml(page.capture());
        assertThat(page.getValue().getHtml()).contains("Why: . By: .");
    }

    /** The character is in the jail already when its client loads the world. */
    @Test
    void login_shouldShowThePage_withoutATeleport_whenThePlayerWasPutIntoTheJailWhileItWasAway() {
        final Player player = mock(Player.class);
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(player, "data/html/jail_in.htm")).thenReturn("<html>In jail</html>");
        final JailHandler handler = mock(JailHandler.class, CALLS_REAL_METHODS);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
                    MockedStatic<EntryPlace> places = mockStatic(EntryPlace.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                places.when(() -> EntryPlace.reasonOf(player)).thenReturn(EntryPlace.Reason.JAILED);
                ReflectionTestUtils.invokeMethod(handler, "onPlayerLogin", new OnPlayerLogin(player, null));
            }
        });
        WorldLoopExtension.passAfter(Duration.ofSeconds(3));

        verify(player).showHtml(any(HtmlDialog.class));
        verify(player, never()).teleToLocation(any(ILocational.class), anyBoolean());
    }
}
