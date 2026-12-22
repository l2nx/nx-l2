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
import app.l2nx.highfive.html.DialogAction.ScriptEvent;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerBypass;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ScriptEventHandlerTest {
    private final Scripts scripts = mock(Scripts.class);
    private final ScriptEventHandler handler = new ScriptEventHandler(scripts);
    private final Player player = mock(Player.class);
    private final Npc npc = mock(Npc.class);

    @Test
    void follow_shouldClickInTheNewScript_whenItOwnsTheName() {
        when(scripts.owns("Vault")).thenReturn(true);

        handler.follow(player, npc, new ScriptEvent("Vault", "open"), null);

        verify(scripts).click("Vault", "open", player, npc);
        verify(player, never()).processScriptEvent(any(), any(), any());
    }

    @Test
    void follow_shouldDoNothing_whenANewScriptIsNamedOnAPageOfNoNpc() {
        when(scripts.owns("Vault")).thenReturn(true);

        handler.follow(player, null, new ScriptEvent("Vault", "open"), null);

        verify(scripts, never()).click(anyString(), anyString(), any(), any());
        verify(player, never()).processScriptEvent(any(), any(), any());
    }

    @Test
    void follow_shouldPassTheInputInTheEvent_whenTheScriptIsAnOldOne() {
        handler.follow(player, npc, new ScriptEvent("Vault", "withdraw"), "5");

        verify(player).processScriptEvent("Vault", "withdraw 5", npc);
    }

    @Test
    void follow_shouldTellTheListeners_whenAnOldScriptIsNamedOnAPageOfNoNpc() {
        try (MockedStatic<EventDispatcher> dispatchers = mockStatic(EventDispatcher.class)) {
            final EventDispatcher dispatcher = mock(EventDispatcher.class);
            dispatchers.when(EventDispatcher::getInstance).thenReturn(dispatcher);

            handler.follow(player, npc, new ScriptEvent("ClassMaster", "setnoble"), null);
            verifyNoInteractions(dispatcher);

            handler.follow(player, null, new ScriptEvent("ClassMaster", "setnoble"), null);
            verify(dispatcher).notifyEventAsync(new OnPlayerBypass(player, "Script ClassMaster setnoble"), player);
        }
    }
}
