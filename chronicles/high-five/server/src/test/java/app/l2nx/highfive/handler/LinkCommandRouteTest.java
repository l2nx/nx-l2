/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class LinkCommandRouteTest {
    private final LinkCommandRoute route = new LinkCommandRoute();

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "_bbshome, true",
        "_friendlist, true",
        "bbs_add_fav, true",
        "_match?class=88&page=1, true",
        "manor_menu_select?ask=1&state=2&time=0, true",
        "_bbsloc;5, false",
        "_bbsteleport;Giran, false",
        "item_268435456_Script Q00464_Oath, false",
        "admin_kill, false"
    })
    void isBuiltByClient_shouldNameTheCommandsNoPageOffers(String link, boolean expected) {
        assertThat(route.isBuiltByClient(link)).isEqualTo(expected);
    }

    @Test
    void follow_shouldTellTheListeners_onlyWhenThePageHasNoNpc() {
        final Player player = mock(Player.class);
        try (MockedStatic<EventDispatcher> dispatchers = mockStatic(EventDispatcher.class)) {
            final EventDispatcher dispatcher = mock(EventDispatcher.class);
            dispatchers.when(EventDispatcher::getInstance).thenReturn(dispatcher);

            route.follow(player, mock(Npc.class), "no_such_command 1");
            verifyNoInteractions(dispatcher);

            route.follow(player, null, "no_such_command 2");
            verify(dispatcher).notifyEventAsync(new OnPlayerBypass(player, "no_such_command 2"), player);
        }
    }
}
