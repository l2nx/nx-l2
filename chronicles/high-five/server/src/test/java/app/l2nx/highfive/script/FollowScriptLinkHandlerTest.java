/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class FollowScriptLinkHandlerTest {
    private final Scripts scripts = mock(Scripts.class);
    private final FollowScriptLinkHandler handler = new FollowScriptLinkHandler(scripts);
    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);

    private MockedStatic<OldScriptEvents> old;

    @BeforeEach
    void setUp() {
        old = mockStatic(OldScriptEvents.class);
    }

    @AfterEach
    void closeStatics() {
        old.close();
    }

    @Test
    void follow_shouldClickInTheNewScript_whenItOwnsTheName() {
        when(scripts.owns("Vault")).thenReturn(true);

        handler.follow(player, npc, new FollowScriptLink("Vault", "open"), null);

        verify(scripts).click("Vault", "open", player, npc);
        old.verifyNoInteractions();
    }

    @Test
    void follow_shouldDoNothing_whenANewScriptIsNamedOnAPageOfNoNpc() {
        when(scripts.owns("Vault")).thenReturn(true);

        handler.follow(player, null, new FollowScriptLink("Vault", "open"), null);

        verify(scripts, never()).click(anyString(), anyString(), any(), any());
        old.verifyNoInteractions();
    }

    @Test
    void follow_shouldPassTheInputInTheEvent_whenTheScriptIsAnOldOne() {
        handler.follow(player, npc, new FollowScriptLink("Vault", "withdraw"), "5");

        old.verify(() -> OldScriptEvents.send(player, "Vault", "withdraw 5", npc));
    }

    @Test
    void follow_shouldTellTheListeners_whenAnOldScriptIsNamedOnAPageOfNoNpc() {
        try (MockedStatic<EventDispatcher> dispatchers = mockStatic(EventDispatcher.class)) {
            final EventDispatcher dispatcher = mock(EventDispatcher.class);
            dispatchers.when(EventDispatcher::getInstance).thenReturn(dispatcher);

            handler.follow(player, npc, new FollowScriptLink("ClassMaster", "setnoble"), null);
            verifyNoInteractions(dispatcher);

            handler.follow(player, null, new FollowScriptLink("ClassMaster", "setnoble"), null);
            verify(dispatcher).notifyEventAsync(new OnPlayerBypass(player, "Script ClassMaster setnoble"), player);
        }
    }
}
